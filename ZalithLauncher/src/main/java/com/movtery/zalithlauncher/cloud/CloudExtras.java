package com.movtery.zalithlauncher.cloud;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.database.Cursor;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/** Entry points for the cloud/ helpers, shown from the More menu. */
public final class CloudExtras {
    private CloudExtras() {
    }

    private static boolean alive(Activity a) {
        return !a.isFinishing() && !a.isDestroyed();
    }

    private static void toast(Activity a, String message) {
        Toast.makeText(a.getApplicationContext(), message, Toast.LENGTH_LONG).show();
    }

    public static void showCapes(Activity activity) {
        new Thread(() -> {
            try {
                List<CloudCape> capes = CloudCapeManager.INSTANCE.load(activity.getApplicationContext());
                activity.runOnUiThread(() -> {
                    if (!alive(activity)) return;
                    if (capes.isEmpty()) {
                        toast(activity, "No capes available");
                        return;
                    }
                    String selected = activity.getSharedPreferences("cloud_cape", Context.MODE_PRIVATE)
                            .getString("id", "");
                    String[] names = new String[capes.size()];
                    for (int i = 0; i < names.length; i++) {
                        CloudCape cape = capes.get(i);
                        names[i] = cape.getTitle() + (cape.getId().equals(selected) ? "  (selected)" : "");
                    }
                    new AlertDialog.Builder(activity)
                            .setTitle("Cloud Capes (preview)")
                            .setItems(names, (d, which) -> previewCape(activity, capes.get(which)))
                            .setNegativeButton("Close", null)
                            .show();
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> toast(activity, "Could not load capes"));
            }
        }, "Cloud-Capes").start();
    }

    private static void previewCape(Activity activity, CloudCape cape) {
        ImageView image = new ImageView(activity);
        image.setImageBitmap(BitmapFactory.decodeFile(cape.getCachedImage().getAbsolutePath()));
        image.setAdjustViewBounds(true);
        image.setMaxHeight((int) (180 * activity.getResources().getDisplayMetrics().density));
        new AlertDialog.Builder(activity)
                .setTitle(cape.getTitle())
                .setMessage("Launcher preview only. Capes are not visible in-game.")
                .setView(image)
                .setPositiveButton("Select", (d, w) -> {
                    activity.getSharedPreferences("cloud_cape", Context.MODE_PRIVATE)
                            .edit().putString("id", cape.getId()).apply();
                    toast(activity, cape.getTitle() + " selected");
                })
                .setNegativeButton("Back", (d, w) -> showCapes(activity))
                .show();
    }

    private static EditText field(Activity a, LinearLayout box, String label, String value, boolean number) {
        TextView title = new TextView(a);
        title.setText(label);
        box.addView(title);
        EditText input = new EditText(a);
        input.setSingleLine(true);
        if (number) input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(value);
        box.addView(input);
        return input;
    }

    private static int number(EditText input, int fallback) {
        try {
            return Math.max(1, Integer.parseInt(input.getText().toString().trim()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static void showFakeTier(Activity activity) {
        kotlin.Pair<FakeFpsConfig, String> saved = FakeTierManager.INSTANCE.load(activity);
        FakeFpsConfig config = saved.getFirst();

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        TextView note = new TextView(activity);
        note.setText("Visual preview only. It does not change real FPS or your rank on any server.");
        box.addView(note);

        EditText tier = field(activity, box, "Fake tier", saved.getSecond(), false);
        Spinner mode = new Spinner(activity);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item,
                new String[]{"OFF", "FIXED", "RANDOM"});
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mode.setAdapter(adapter);
        mode.setSelection(config.getMode().ordinal());
        box.addView(mode);
        EditText fixed = field(activity, box, "Fixed FPS", String.valueOf(config.getFixed()), true);
        EditText min = field(activity, box, "Random minimum", String.valueOf(config.getMinimum()), true);
        EditText max = field(activity, box, "Random maximum", String.valueOf(config.getMaximum()), true);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(box);
        new AlertDialog.Builder(activity)
                .setTitle("Fake Tier & FPS")
                .setView(scroll)
                .setPositiveButton("Save", (d, w) -> {
                    FakeFpsConfig next = new FakeFpsConfig(
                            FakeFpsMode.values()[mode.getSelectedItemPosition()],
                            number(fixed, 1000), number(min, 1200), number(max, 1400));
                    String name = tier.getText().toString().trim();
                    if (name.isEmpty()) name = "Vanilla";
                    FakeTierManager.INSTANCE.save(activity, next, name);
                    int fps = FakeTierManager.INSTANCE.previewHudFps(next);
                    toast(activity, "Preview: " + name + (fps < 0 ? "" : " | " + fps + " FPS"));
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private static final java.util.concurrent.atomic.AtomicBoolean FIXING =
            new java.util.concurrent.atomic.AtomicBoolean();

    /**
     * Makes worlds copied into saves/ visible to the game. The silent pass only un-nests
     * folders; the manual one also extracts archives and shows a report.
     */
    public static void fixWorlds(Activity activity, File gameDir, boolean manual) {
        if (!FIXING.compareAndSet(false, true)) return;
        new Thread(() -> {
            String message;
            int changed = 0;
            try {
                File saves = new File(gameDir, "saves");
                if (!saves.isDirectory() && !saves.mkdirs()) {
                    throw new java.io.IOException("Cannot create " + saves);
                }
                StringBuilder report = new StringBuilder();
                File[] files = manual ? saves.listFiles() : null;
                if (files != null) {
                    for (File file : files) {
                        String lower = file.getName().toLowerCase(java.util.Locale.ROOT);
                        if (!file.isFile() || !(lower.endsWith(".zip") || lower.endsWith(".mcworld"))) continue;
                        if (lower.endsWith(".mcworld")) {
                            report.append("Bedrock world, Java cannot open it: ").append(file.getName()).append('\n');
                            continue;
                        }
                        try {
                            CloudWorldImportFixer.INSTANCE.importZip(file, saves);
                            report.append("Extracted: ").append(file.getName()).append('\n');
                            changed++;
                            if (!file.renameTo(new File(saves, file.getName() + ".imported"))) {
                                report.append("Delete this zip yourself: ").append(file.getName()).append('\n');
                            }
                        } catch (Throwable t) {
                            report.append("Failed: ").append(file.getName()).append(" - ")
                                    .append(t.getMessage()).append('\n');
                        }
                    }
                }
                CloudWorldImportFixer.WorldRepairReport result =
                        CloudWorldImportFixer.INSTANCE.quickRepairReport(saves);
                changed += result.getRepaired().size();
                File[] worlds = saves.listFiles();
                if (manual && worlds != null) {
                    for (File world : worlds) {
                        if (new File(world, "db").isDirectory()) {
                            report.append("Bedrock world, Java cannot open it: ").append(world.getName()).append('\n');
                        }
                    }
                }
                message = "Saves folder:\n" + saves.getAbsolutePath() + "\n\n" + report + result.asText();
            } catch (Throwable t) {
                message = "Could not check worlds: " + t.getMessage();
            } finally {
                FIXING.set(false);
            }
            String text = message;
            int count = changed;
            activity.runOnUiThread(() -> {
                if (!alive(activity)) return;
                if (manual) {
                    new AlertDialog.Builder(activity)
                            .setTitle("Fix Worlds")
                            .setMessage(text)
                            .setPositiveButton("OK", null)
                            .show();
                } else if (count > 0) {
                    toast(activity, "Fixed " + count + " world folder(s)");
                }
            });
        }, "Cloud-World-Fix").start();
    }

    /** gameDir is the folder of the selected version; the world goes into gameDir/saves. */
    public static void importWorld(Activity activity, Uri uri, File gameDir) {
        Context app = activity.getApplicationContext();
        toast(activity, "Importing world...");
        new Thread(() -> {
            File folder = new File(app.getCacheDir(), "world-import-" + System.nanoTime());
            File zip = null;
            String message;
            try {
                String name = "Imported World.zip";
                try (Cursor c = app.getContentResolver().query(uri,
                        new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    if (c != null && c.moveToFirst() && c.getString(0) != null) {
                        name = new File(c.getString(0)).getName();
                    }
                }
                if (!folder.mkdirs()) throw new java.io.IOException("Cannot create temporary folder");
                zip = new File(folder, name);
                try (InputStream in = app.getContentResolver().openInputStream(uri);
                     OutputStream out = new FileOutputStream(zip)) {
                    byte[] buffer = new byte[32 * 1024];
                    long total = 0;
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        total += n;
                        if (total > 512L * 1024 * 1024) throw new java.io.IOException("World is larger than 512 MB");
                        out.write(buffer, 0, n);
                    }
                }
                CloudWorldImportFixer.ImportResult result =
                        CloudWorldImportFixer.INSTANCE.importZip(zip, new File(gameDir, "saves"));
                message = "World imported: " + result.getDirectory().getName();
            } catch (Throwable t) {
                message = "Import failed: " + t.getMessage();
            } finally {
                if (zip != null) zip.delete();
                folder.delete();
            }
            String done = message;
            activity.runOnUiThread(() -> toast(activity, done));
        }, "Cloud-World-Import").start();
    }
}
