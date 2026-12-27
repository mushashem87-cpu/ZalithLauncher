package net.kdt.pojavlaunch.fragments;

import static com.movtery.zalithlauncher.event.single.RefreshVersionsEvent.MODE.END;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.movtery.anim.AnimPlayer;
import com.movtery.anim.animations.Animations;
import com.movtery.zalithlauncher.InfoCenter;
import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.databinding.FragmentLauncherBinding;
import com.movtery.zalithlauncher.event.single.AccountUpdateEvent;
import com.movtery.zalithlauncher.event.single.LaunchGameEvent;
import com.movtery.zalithlauncher.event.single.RefreshVersionsEvent;
import com.movtery.zalithlauncher.feature.version.Version;
import com.movtery.zalithlauncher.feature.version.utils.VersionIconUtils;
import com.movtery.zalithlauncher.feature.version.VersionInfo;
import com.movtery.zalithlauncher.feature.version.VersionsManager;
import com.movtery.zalithlauncher.task.TaskExecutors;
import com.movtery.zalithlauncher.ui.fragment.AboutFragment;
import com.movtery.zalithlauncher.ui.fragment.ControlButtonFragment;
import com.movtery.zalithlauncher.ui.fragment.FilesFragment;
import com.movtery.zalithlauncher.ui.fragment.FragmentWithAnim;
import com.movtery.zalithlauncher.ui.fragment.VersionManagerFragment;
import com.movtery.zalithlauncher.ui.fragment.VersionsListFragment;
import com.movtery.zalithlauncher.ui.subassembly.account.AccountViewWrapper;
import com.movtery.zalithlauncher.utils.path.PathManager;
import com.movtery.zalithlauncher.utils.ZHTools;
import com.movtery.zalithlauncher.utils.anim.ViewAnimUtils;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

public class MainMenuFragment extends FragmentWithAnim {
    public static final String TAG = "MainMenuFragment";
    private FragmentLauncherBinding binding;
    private AccountViewWrapper accountViewWrapper;

    private com.movtery.zalithlauncher.feature.theme.ThemedHome home;

    private final androidx.activity.result.ActivityResultLauncher<String> picturePicker = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || getContext() == null) return;
                java.io.File target = new java.io.File(requireContext().getFilesDir(), "home_picture");
                java.io.File temp = new java.io.File(target.getPath() + ".part");
                try {
                    try (java.io.InputStream in = requireContext().getContentResolver().openInputStream(uri);
                         java.io.OutputStream out = new java.io.FileOutputStream(temp)) {
                        byte[] buffer = new byte[32 * 1024];
                        int n;
                        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                    }
                    if (temp.length() == 0 || !temp.renameTo(target)) throw new java.io.IOException("save failed");
                } catch (Throwable t) {
                    temp.delete();
                    Toast.makeText(requireContext(), "Could not open this picture", Toast.LENGTH_SHORT).show();
                }
                requireActivity().recreate();
            });

    private com.movtery.zalithlauncher.utils.skin.SkinManagerDialog skinManagerDialog;
    private final androidx.activity.result.ActivityResultLauncher<String> skinPicker = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && skinManagerDialog != null) skinManagerDialog.onSkinPicked(uri);
            });

    private final androidx.activity.result.ActivityResultLauncher<String> worldPicker = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || getActivity() == null) return;
                java.io.File gameDir = currentGameDir();
                if (gameDir == null) {
                    Toast.makeText(requireContext(), "Select an installed version first", Toast.LENGTH_SHORT).show();
                    return;
                }
                com.movtery.zalithlauncher.cloud.CloudExtras.importWorld(requireActivity(), uri, gameDir);
            });

    /** Reflection keeps this independent of the Version class signature. */
    private java.io.File currentGameDir() {
        try {
            Version version = VersionsManager.INSTANCE.getCurrentVersion();
            if (version == null) return null;
            Object dir = version.getClass().getMethod("getGameDir").invoke(version);
            return dir instanceof java.io.File ? (java.io.File) dir : null;
        } catch (Exception e) {
            return null;
        }
    }

    public MainMenuFragment() {
        super(R.layout.fragment_launcher);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentLauncherBinding.inflate(getLayoutInflater());
        accountViewWrapper = new AccountViewWrapper(this, binding.viewAccount);
        accountViewWrapper.refreshAccountInfo();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.aboutText.setText(InfoCenter.replaceName(requireActivity(), R.string.about_tab));
        binding.themesButton.setOnClickListener(v -> com.movtery.zalithlauncher.feature.theme.ThemePickerDialog.show(requireActivity()));
        binding.aboutButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, AboutFragment.class, AboutFragment.TAG, null));
        binding.customControlButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, ControlButtonFragment.class, ControlButtonFragment.TAG, null));
        binding.openMainDirButton.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putString(FilesFragment.BUNDLE_LIST_PATH, PathManager.DIR_GAME_HOME);
            ZHTools.swapFragmentWithAnim(this, FilesFragment.class, FilesFragment.TAG, bundle);
        });
        binding.installJarButton.setOnClickListener(v -> runInstallerWithConfirmation(false));
        binding.installJarButton.setOnLongClickListener(v -> {
            runInstallerWithConfirmation(true);
            return true;
        });
        binding.shareLogsButton.setOnClickListener(v -> ZHTools.shareLogs(requireActivity()));

        binding.version.setOnClickListener(v -> {
            if (!isTaskRunning()) {
                ZHTools.swapFragmentWithAnim(this, VersionsListFragment.class, VersionsListFragment.TAG, null);
            } else {
                ViewAnimUtils.setViewAnim(binding.version, Animations.Shake);
                TaskExecutors.runInUIThread(() -> Toast.makeText(requireContext(), R.string.version_manager_task_in_progress, Toast.LENGTH_SHORT).show());
            }
        });
        binding.managerProfileButton.setOnClickListener(v -> {
            if (!isTaskRunning()) {
                ViewAnimUtils.setViewAnim(binding.managerProfileButton, Animations.Pulse);
                ZHTools.swapFragmentWithAnim(this, VersionManagerFragment.class, VersionManagerFragment.TAG, null);
            } else {
                ViewAnimUtils.setViewAnim(binding.managerProfileButton, Animations.Shake);
                TaskExecutors.runInUIThread(() -> Toast.makeText(requireContext(), R.string.version_manager_task_in_progress, Toast.LENGTH_SHORT).show());
            }
        });

        binding.playButton.setOnClickListener(v -> EventBus.getDefault().post(new LaunchGameEvent()));

        binding.versionName.setSelected(true);
        binding.versionInfo.setSelected(true);

        buildThemedHome();
        refreshCurrentVersion();
        binding.getRoot().post(() -> com.movtery.zalithlauncher.feature.cutscene.LaunchCutscene.runWhenFinished(() -> {
            if (!isAdded() || getActivity() == null) return;
            com.movtery.zalithlauncher.feature.theme.ThemePackageManager.installMissingBundled(
                    requireContext(),
                    new com.movtery.zalithlauncher.feature.theme.ThemePackageManager.Listener() {
                        @Override public void onProgress(int percent, String stage) {
                            // Quiet first-run setup: no blocking download screen or forced dialog.
                        }
                        @Override public void onComplete(boolean success, String message) {
                            if (!isAdded() || getActivity() == null) return;
                            android.content.Context context = requireContext();
                            int selected = com.movtery.zalithlauncher.feature.theme.ThemeManager.getStyle(context);
                            if (!com.movtery.zalithlauncher.feature.theme.ThemePackageManager.isInstalled(context, selected)) {
                                selected = -1;
                                for (int i = 0; i < com.movtery.zalithlauncher.feature.theme.ThemeManager.NAMES.length; i++) {
                                    if (com.movtery.zalithlauncher.feature.theme.ThemePackageManager.isInstalled(context, i)) {
                                        selected = i;
                                        break;
                                    }
                                }
                            }
                            if (selected >= 0) com.movtery.zalithlauncher.feature.theme.ThemeManager.select(getActivity(), selected);
                        }
                    });
        }));
    }

    private void buildThemedHome() {
        ViewGroup root = (ViewGroup) binding.getRoot();
        // Keep the old views (their click logic is reused) inside a hidden holder
        android.widget.FrameLayout hidden = new android.widget.FrameLayout(requireContext());
        hidden.setVisibility(View.GONE);
        View account = binding.viewAccount.getRoot();
        home = new com.movtery.zalithlauncher.feature.theme.ThemedHome(requireContext(), account, this::onHomeAction);
        View menu = binding.launcherMenu, play = binding.playLayout;
        root.removeView(menu);
        root.removeView(play);
        hidden.addView(menu);
        hidden.addView(play);
        root.addView(hidden, new ViewGroup.LayoutParams(0, 0));
        root.addView(home.root, new ViewGroup.LayoutParams(-1, -1));
    }

    private void onHomeAction(int id) {
        switch (id) {
            case 0:
                if (com.movtery.zalithlauncher.feature.theme.ThemeManager.isAnimated(requireContext())) {
                    com.movtery.zalithlauncher.feature.cutscene.BurstView.show(requireActivity(),
                            com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(requireContext()), 900);
                }
                binding.playButton.performClick();
                break;
            case 1: binding.version.performClick(); break;
            case 2: clickActivity(R.id.download_button); break;
            case 3: binding.viewAccount.getRoot().performClick(); break;
            case 4: clickActivity(R.id.setting_button); break;
            case 5:
                // Wallpaper system disabled by Cloud Launcher Ultimate update
                android.widget.Toast.makeText(requireContext(), "Themes manage backgrounds automatically", android.widget.Toast.LENGTH_SHORT).show();
                break;
            case 6: new com.movtery.zalithlauncher.feature.recorder.ClipsDialog(requireActivity()).show(); break;
            case 7: binding.themesButton.performClick(); break;
            case 8: binding.customControlButton.performClick(); break;
            case 10:
                // Picture card is locked to the active theme artwork (no arbitrary user image)
                android.widget.Toast.makeText(requireContext(), "Card picture is locked to active theme", android.widget.Toast.LENGTH_SHORT).show();
                break;
            default:
                com.movtery.zalithlauncher.feature.theme.ThemedHome.more(requireContext(),
                        new String[]{"Cloud Pro Code", "Themes", "Controls", "Skin Wardrobe", "Open game folder", "Install .jar", "Install .jar (custom args)",
                                "Share logs", "About", "Manage current version", "Replay Intro Cutscene",
                                com.movtery.zalithlauncher.feature.cutscene.LaunchCutscene.isEnabled(requireContext())
                                        ? "Intro on startup: ON" : "Intro on startup: OFF",
                                "Cloud Capes", "Fake Tier & FPS", "Import World (.zip)", "Fix Worlds"},
                        new Runnable[]{() -> com.movtery.zalithlauncher.feature.cloudmenu.CloudSetupCodeDialog.show(requireActivity()), binding.themesButton::performClick, binding.customControlButton::performClick,
                                () -> {
                                    skinManagerDialog = new com.movtery.zalithlauncher.utils.skin.SkinManagerDialog(
                                            requireActivity(), () -> skinPicker.launch("image/*"));
                                    skinManagerDialog.show();
                                },
                                binding.openMainDirButton::performClick, binding.installJarButton::performClick,
                                binding.installJarButton::performLongClick, binding.shareLogsButton::performClick,
                                binding.aboutButton::performClick, () -> {
                            if (VersionsManager.INSTANCE.getCurrentVersion() != null) binding.managerProfileButton.performClick();
                        }, () -> com.movtery.zalithlauncher.feature.cutscene.LaunchCutscene.replay(requireActivity()),
                                () -> {
                                    boolean on = !com.movtery.zalithlauncher.feature.cutscene.LaunchCutscene.isEnabled(requireContext());
                                    com.movtery.zalithlauncher.feature.cutscene.LaunchCutscene.setEnabled(requireContext(), on);
                                    Toast.makeText(requireContext(), on ? "Intro cutscene ON" : "Intro cutscene OFF", Toast.LENGTH_SHORT).show();
                                },
                                () -> com.movtery.zalithlauncher.cloud.CloudExtras.showCapes(requireActivity()),
                                () -> com.movtery.zalithlauncher.cloud.CloudExtras.showFakeTier(requireActivity()),
                                () -> worldPicker.launch("application/zip"),
                                () -> {
                                    java.io.File gameDir = currentGameDir();
                                    if (gameDir == null) {
                                        Toast.makeText(requireContext(), "Select an installed version first", Toast.LENGTH_SHORT).show();
                                    } else {
                                        com.movtery.zalithlauncher.cloud.CloudExtras.fixWorlds(requireActivity(), gameDir, true);
                                    }
                                }});
        }
    }

    private void clickActivity(int id) {
        View v = requireActivity().findViewById(id);
        if (v != null) v.performClick();
    }

    private void setTopBar(int visibility) {
        View bar = requireActivity().findViewById(R.id.top_layout);
        if (bar != null) bar.setVisibility(visibility);
    }

    private void refreshCurrentVersion() {
        Version version = VersionsManager.INSTANCE.getCurrentVersion();

        int versionInfoVisibility;
        if (version != null) {
            binding.versionName.setText(version.getVersionName());
            VersionInfo versionInfo = version.getVersionInfo();
            if (versionInfo != null) {
                binding.versionInfo.setText(versionInfo.getInfoString());
                versionInfoVisibility = View.VISIBLE;
            } else versionInfoVisibility = View.GONE;

            new VersionIconUtils(version).start(binding.versionIcon);
            binding.managerProfileButton.setVisibility(View.VISIBLE);
        } else {
            binding.versionName.setText(R.string.version_no_versions);
            binding.managerProfileButton.setVisibility(View.GONE);
            versionInfoVisibility = View.GONE;
        }
        binding.versionInfo.setVisibility(versionInfoVisibility);
        if (home != null) {
            Runnable sync = () -> home.setVersion(binding.versionName.getText(),
                    binding.versionInfo.getVisibility() == View.VISIBLE ? binding.versionInfo.getText() : "",
                    binding.versionIcon.getDrawable());
            sync.run();
            home.root.postDelayed(sync, 600); // the icon may load late
        }
    }

    @Subscribe()
    public void event(RefreshVersionsEvent event) {
        if (event.getMode() == END) {
            TaskExecutors.runInUIThread(this::refreshCurrentVersion);
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void event(AccountUpdateEvent event) {
        if (accountViewWrapper != null) accountViewWrapper.refreshAccountInfo();
    }

    @Override
    public void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
        setTopBar(View.GONE);
        java.io.File gameDir = currentGameDir();
        if (gameDir != null) com.movtery.zalithlauncher.cloud.CloudExtras.fixWorlds(requireActivity(), gameDir, false);
    }

    @Override
    public void onStop() {
        super.onStop();
        EventBus.getDefault().unregister(this);
        setTopBar(View.VISIBLE);
    }

    private void runInstallerWithConfirmation(boolean isCustomArgs) {
        if (ProgressKeeper.getTaskCount() == 0)
            Tools.installMod(requireActivity(), isCustomArgs);
        else
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
    }

    @Override
    public void slideIn(AnimPlayer animPlayer) {
        animPlayer.apply(new AnimPlayer.Entry(home.root, Animations.BounceEnlarge));
    }

    @Override
    public void slideOut(AnimPlayer animPlayer) {
        animPlayer.apply(new AnimPlayer.Entry(home.root, Animations.FadeOutUp));
    }
}
