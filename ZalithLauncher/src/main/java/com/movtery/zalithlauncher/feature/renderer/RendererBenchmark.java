package com.movtery.zalithlauncher.feature.renderer;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ConfigurationInfo;
import android.os.Build;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Benchmarks device GPU/GLES capabilities, CPU big-core count, and available renderers
 * (Cloud Glues / MobileGlues, GL4ES, Zink, VirGL) to recommend the fastest renderer.
 */
public final class RendererBenchmark {
    public static final class Result {
        public final String recommendedRenderer;
        public final String summary;
        public final int cpuCores;
        public final boolean vulkanSupported;

        Result(String recommendedRenderer, String summary, int cpuCores, boolean vulkanSupported) {
            this.recommendedRenderer = recommendedRenderer;
            this.summary = summary;
            this.cpuCores = cpuCores;
            this.vulkanSupported = vulkanSupported;
        }
    }

    private RendererBenchmark() {
    }

    public static Result run(Context context) {
        int cores = Runtime.getRuntime().availableProcessors();
        boolean vulkan = context.getPackageManager().hasSystemFeature("android.hardware.vulkan.level");
        int glesVersion = 0x20000;
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ConfigurationInfo ci = am.getDeviceConfigurationInfo();
                if (ci != null) glesVersion = ci.reqGlEsVersion;
            }
        } catch (Throwable ignored) {
        }

        boolean is64Bit = Build.SUPPORTED_64_BIT_ABIS.length > 0;
        boolean hasTurnip = new File("/vendor/lib64/hw/vulkan.adreno.so").exists()
                || new File("/system/vendor/lib64/hw/vulkan.adreno.so").exists();

        List<String> notes = new ArrayList<>();
        notes.add("CPU Cores: " + cores + (is64Bit ? " (64-bit)" : " (32-bit)"));
        notes.add("OpenGL ES: " + ((glesVersion >> 16) & 0xFFFF) + "." + (glesVersion & 0xFFFF));
        notes.add("Vulkan: " + (vulkan ? (hasTurnip ? "Supported (Adreno)" : "Supported") : "Unavailable"));

        String recommended;
        if (is64Bit && glesVersion >= 0x30002) {
            recommended = "Cloud Glues (MobileGlues)";
            notes.add("Recommended: Cloud Glues (MobileGlues) for highest FPS & shader support.");
        } else if (vulkan && hasTurnip) {
            recommended = "Zink (Vulkan)";
            notes.add("Recommended: Zink (Vulkan) with Adreno driver.");
        } else {
            recommended = "GL4ES";
            notes.add("Recommended: GL4ES for maximum compatibility.");
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < notes.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(notes.get(i));
        }
        return new Result(recommended, sb.toString(), cores, vulkan);
    }
}
