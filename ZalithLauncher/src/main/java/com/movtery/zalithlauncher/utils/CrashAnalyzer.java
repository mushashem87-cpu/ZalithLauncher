package com.movtery.zalithlauncher.utils;

import android.content.Context;

import com.movtery.zalithlauncher.feature.version.Version;
import com.movtery.zalithlauncher.feature.version.VersionsManager;
import com.movtery.zalithlauncher.utils.path.PathManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes latestlog.txt, crash-reports, and launcher exceptions to identify
 * the root cause and the exact causing mod, explaining it clearly in Arabic/English.
 */
public final class CrashAnalyzer {
    private static final Pattern[] MOD_PATTERNS = new Pattern[]{
            Pattern.compile("Suspected Mods:\\s*([^\\r\\n]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("Mixin apply for mod\\s+([a-zA-Z0-9_.-]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("from mod\\s+([a-zA-Z0-9_.-]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("Mod ID:\\s*'([^']+)'", Pattern.CASE_INSENSITIVE),
            Pattern.compile("Mod\\s+'([^']+)'\\s+(?:requires|is|failed|crashed)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("Could not execute entrypoint stage '[^']+' due to errors, provided by '([^']+)'", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\(([a-zA-Z0-9_-]+-[0-9][^)\\s]*\\.jar)\\)")
    };

    private CrashAnalyzer() {}

    private static boolean isArabic(Context ctx) {
        try {
            Locale locale = ctx != null
                    ? ctx.getResources().getConfiguration().getLocales().get(0)
                    : Locale.getDefault();
            return locale != null && "ar".equalsIgnoreCase(locale.getLanguage());
        } catch (Throwable ignored) {
            return "ar".equalsIgnoreCase(Locale.getDefault().getLanguage());
        }
    }

    private static String stackTraceOf(Throwable e) {
        if (e == null) return "";
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        e.printStackTrace(pw);
        pw.flush();
        return sw.toString();
    }

    public static String diagnoseThrowable(Context ctx, Throwable e) {
        if (e == null) return null;
        String lower = stackTraceOf(e).toLowerCase(Locale.US);
        boolean ar = isArabic(ctx);

        if (lower.contains("unknownhostexception")
                || lower.contains("eai_nodata")
                || lower.contains("unable to resolve host")
                || lower.contains("failed to connect")
                || lower.contains("connectexception")
                || lower.contains("sockettimeoutexception")
                || lower.contains("sslhandshakeexception")) {
            return ar
                    ? "🌐 مشكلة بالإنترنت أو الـ DNS:\nاللانشر ما قدر يتصل بسيرفر التحميل.\n\nالحل:\n• تأكد من الإنترنت أو بدّل الشبكة.\n• فعّل Private DNS من إعدادات الهاتف على: dns.google\n• أو بدّل مصدر التحميل (Mirror) من إعدادات اللانشر."
                    : "🌐 Network / DNS Error:\nUnable to reach the download server.\n\nFix:\n• Check your internet or switch networks.\n• Set Android Private DNS to: dns.google\n• Or switch Download Mirror in Launcher Settings.";
        }

        if (lower.contains("enospc") || lower.contains("no space left on device")) {
            return ar
                    ? "💾 ذاكرة الجهاز ممتلئة:\nماكو مساحة كافية. فرّغ شوية مساحة وحاول مرة ثانية."
                    : "💾 Storage Full:\nNot enough free space on your device.";
        }

        if (lower.contains("outofmemoryerror") || lower.contains("pthread_create")) {
            return ar
                    ? "🧠 الرام ممتلئ (Out of Memory):\nقلّل الرام المخصص من إعدادات اللانشر أو قفّل التطبيقات بالخلفية."
                    : "🧠 Out of Memory:\nLower allocated RAM in Launcher Settings or close background apps.";
        }

        if (lower.contains("accessdeniedexception") || lower.contains("eacces") || lower.contains("permission denied")) {
            return ar
                    ? "🔒 مشكلة صلاحيات الملفات:\nتأكد إن اللانشر عنده صلاحية الوصول للتخزين من إعدادات الهاتف."
                    : "🔒 Permission Denied:\nEnsure storage permission is granted in Android Settings.";
        }

        if (lower.contains("jsonsyntaxexception") || lower.contains("zipexception")
                || lower.contains("eofexception") || lower.contains("sha1")) {
            return ar
                    ? "📦 ملف تالف أو تحميل ناقص:\nأعد تحميل النسخة أو احذف آخر مود/ملف ضفته."
                    : "📦 Corrupted or Incomplete File:\nRe-download the version or remove recently added mods.";
        }

        return null;
    }

    public static String formatErrorDialog(Context ctx, String rolledMessage, Throwable e) {
        String diagnosis = diagnoseThrowable(ctx, e);
        String raw = (rolledMessage != null && !rolledMessage.trim().isEmpty())
                ? rolledMessage
                : (e != null && e.getMessage() != null ? e.getMessage() : (e != null ? e.getClass().getSimpleName() : "Unknown error"));
        return diagnosis != null ? (diagnosis + "\n\n──────────\n" + raw) : raw;
    }

    public static String analyzeGameCrash(Context ctx, int exitCode, boolean isSignal) {
        boolean ar = isArabic(ctx);
        List<String> logLines = new ArrayList<>();
        logLines.addAll(readTailLines(new File(PathManager.DIR_GAME_HOME, "latestlog.txt"), 400));

        File recentCrash = findRecentCrashReport();
        if (recentCrash != null) {
            logLines.addAll(readHeadLines(recentCrash, 80));
        }

        StringBuilder sb = new StringBuilder();
        for (String l : logLines) sb.append(l).append('\n');
        String fullText = sb.toString();
        String lower = fullText.toLowerCase(Locale.US);

        Set<String> suspectMods = findSuspectMods(fullText);
        String diagnosis = diagnoseLog(ar, lower, suspectMods, exitCode, isSignal);
        List<String> keyLines = extractKeyErrorLines(logLines);

        StringBuilder out = new StringBuilder();
        out.append(diagnosis);

        if (!suspectMods.isEmpty()) {
            out.append("\n\n");
            out.append(ar ? "🎯 المود المسبب / المشتبه به: " : "🎯 Suspected Mod(s): ");
            out.append(String.join(", ", suspectMods));
        }

        if (!keyLines.isEmpty()) {
            out.append("\n\n");
            out.append(ar ? "📄 أهم سطور السجل (latestlog.txt):" : "📄 Key error lines (latestlog.txt):");
            out.append('\n');
            for (String kl : keyLines) {
                out.append("• ").append(kl).append('\n');
            }
        }
        return out.toString().trim();
    }

    private static Set<String> findSuspectMods(String text) {
        Set<String> found = new LinkedHashSet<>();
        for (Pattern p : MOD_PATTERNS) {
            Matcher m = p.matcher(text);
            while (m.find() && found.size() < 4) {
                String mod = m.group(1);
                if (mod != null) {
                    mod = mod.trim();
                    if (!mod.isEmpty()
                            && !"minecraft".equalsIgnoreCase(mod)
                            && !"java".equalsIgnoreCase(mod)
                            && !"fabricloader".equalsIgnoreCase(mod)
                            && !"forge".equalsIgnoreCase(mod)
                            && !"neoforge".equalsIgnoreCase(mod)
                            && !"unknown".equalsIgnoreCase(mod)) {
                        found.add(mod);
                    }
                }
            }
        }
        return found;
    }

    private static String diagnoseLog(boolean ar, String lower, Set<String> suspectMods, int exitCode, boolean isSignal) {
        if (lower.contains("failed to encode packet 'serverbound/minecraft:hello'")
                || lower.contains("serverbound/minecraft:hello")
                || lower.contains("name is too long")) {
            return ar
                    ? "👤 مشكلة باسم الحساب!\nاسم حسابك المحلي أطول من 16 حرف أو بيه مسافات أو حروف عربية/رموز.\n\nالحل: افتح الحسابات وغيّر الاسم لإنجليزي قصير بدون مسافات (مثل: Steve123)."
                    : "👤 Account Username Error!\nYour username is over 16 chars, has spaces, or non-English symbols.\n\nFix: Use a short English username with no spaces.";
        }

        if (lower.contains("incompatible mod set")
                || lower.contains("modresolutionexception")
                || lower.contains("missing or unsupported mandatory dependencies")
                || lower.contains("requires version")
                || lower.contains("could not find required mod")
                || lower.contains("mod loading has failed")) {
            return ar
                    ? "🧩 تعارض أو نقص بالمودات:\nاكو مود ناقص أو إصداره ما يطابق نسخة ماينكرافت الحالية.\n\nالحل: تأكد إن المودات نفس نسخة اللعبة وثبّت المودات المطلوبة (مثل Fabric API)."
                    : "🧩 Mod Conflict / Missing Dependency:\nA mod is missing a dependency or targets a different Minecraft version.";
        }

        if (lower.contains("mixinapplyerror")
                || lower.contains("mixintransformererror")
                || lower.contains("critical injection failure")
                || lower.contains("could not execute entrypoint")) {
            return ar
                    ? "🧩 كراش بسبب مود (Mixin / Entrypoint):\nأحد المودات تعارض وية اللعبة أو مود ثاني.\n\nالحل: عطّل أو احذف المود المذكور بالأسفل وجرب تشغّل اللعبة."
                    : "🧩 Mod Crash (Mixin / Entrypoint):\nA mod conflicted with the game or another mod. Disable the suspected mod below.";
        }

        if (lower.contains("unsupportedclassversionerror")
                || lower.contains("compiled by a more recent version of the java runtime")
                || lower.contains("class file version")) {
            return ar
                    ? "☕ إصدار الجافا غير متوافق:\nالنسخة أو المود يحتاج جافا أحدث.\n\nالحل: اختر Java 21 (لإصدارات 1.20.5+) أو Java 17 (لإصدارات 1.18–1.20.4) من إعدادات النسخة."
                    : "☕ Wrong Java Version:\nSwitch to Java 21 (1.20.5+) or Java 17 (1.18–1.20.4) in version settings.";
        }

        if (lower.contains("outofmemoryerror")
                || lower.contains("could not reserve enough space for object heap")
                || lower.contains("gl_out_of_memory")
                || exitCode == 137
                || exitCode == 9) {
            return ar
                    ? "🧠 اللعبة طفت بسبب الرام (Out of Memory):\nالرام المخصص عالي على الجهاز أو الشادر والمودات سحبوا الذاكرة.\n\nالحل: قلّل الرام من إعدادات اللانشر (1500–2200MB أنسب شي) وخفف المودات/الشادر."
                    : "🧠 Out of Memory Crash:\nLower allocated RAM (1500–2200MB is safest) and reduce heavy shaders/mods.";
        }

        if (lower.contains("glfw error")
                || lower.contains("egl_bad")
                || (lower.contains("shader") && lower.contains("error"))
                || lower.contains("opengl")
                || lower.contains("vkresult")
                || lower.contains("zink")
                || exitCode == 139
                || (isSignal && exitCode == 11)) {
            return ar
                    ? "🎨 مشكلة بالريندر أو الشادر (Renderer / OpenGL):\nالريندر الحالي أو الشادر ما توافق وية معالج الرسوميات.\n\nالحل: غيّر الـ Renderer من إعدادات الفيديو (جرّب Holy GL4ES أو Zink أو MobileGLUES) أو عطّل الشادر."
                    : "🎨 Renderer / Shader Crash:\nSwitch Renderer in Video Settings (Holy GL4ES, Zink, MobileGLUES) or disable shaders.";
        }

        if (!suspectMods.isEmpty()) {
            return ar
                    ? "🧩 صار كراش بأحد المودات:\nجرّب تعطل أو تحذف المود المذكور بالأسفل وتشغّل اللعبة مرة ثانية."
                    : "🧩 Mod-Related Crash:\nTry disabling or removing the suspected mod listed below.";
        }

        return ar
                ? "⚠️ اللعبة توقفت بشكل غير متوقع (كود الخروج: " + exitCode + ").\nراجع أهم سطور السجل بالأسفل أو اضغط Share Log."
                : "⚠️ Game exited unexpectedly (exit code: " + exitCode + ").\nCheck the key log lines below or tap Share Log.";
    }

    private static File findRecentCrashReport() {
        try {
            Version v = VersionsManager.INSTANCE.getCurrentVersion();
            if (v == null || v.getGameDir() == null) return null;
            File dir = new File(v.getGameDir(), "crash-reports");
            File[] files = dir.listFiles((d, name) -> name.endsWith(".txt"));
            if (files == null || files.length == 0) return null;
            Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
            File newest = files[0];
            if (System.currentTimeMillis() - newest.lastModified() <= 180_000L) {
                return newest;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static List<String> extractKeyErrorLines(List<String> lines) {
        List<String> matches = new ArrayList<>();
        for (int i = lines.size() - 1; i >= 0 && matches.size() < 6; i--) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) continue;
            String lower = line.toLowerCase(Locale.US);
            if (lower.contains("caused by:")
                    || lower.contains("exception:")
                    || lower.contains("/fatal")
                    || lower.contains("[fatal]")
                    || lower.contains("suspected mods:")
                    || lower.contains("incompatible mod")
                    || lower.contains("failed to encode")
                    || lower.contains("outofmemoryerror")
                    || lower.contains("unsupportedclassversionerror")
                    || lower.contains("glfw error")
                    || (lower.contains("/error]") && !lower.contains("soundengine"))) {
                if (line.length() > 220) line = line.substring(0, 217) + "...";
                matches.add(0, line);
            }
        }
        return matches;
    }

    private static List<String> readTailLines(File file, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (file == null || !file.exists() || !file.isFile()) return lines;
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                lines.add(line);
                if (lines.size() > maxLines) lines.remove(0);
            }
        } catch (Throwable ignored) {
        }
        return lines;
    }

    private static List<String> readHeadLines(File file, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (file == null || !file.exists() || !file.isFile()) return lines;
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null && lines.size() < maxLines) {
                lines.add(line);
            }
        } catch (Throwable ignored) {
        }
        return lines;
    }
}
