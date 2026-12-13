package net.kdt.pojavlaunch;

import static net.kdt.pojavlaunch.Tools.currentDisplayMetrics;
import static org.lwjgl.glfw.CallbackBridge.sendKeyPress;
import static org.lwjgl.glfw.CallbackBridge.windowHeight;
import static org.lwjgl.glfw.CallbackBridge.windowWidth;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.IBinder;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.movtery.anim.AnimPlayer;
import com.movtery.anim.animations.Animations;
import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.context.ContextExecutor;
import com.movtery.zalithlauncher.databinding.ActivityGameBinding;
import com.movtery.zalithlauncher.databinding.ViewControlMenuBinding;
import com.movtery.zalithlauncher.databinding.ViewGameMenuBinding;
import com.movtery.zalithlauncher.event.single.RefreshHotbarEvent;
import com.movtery.zalithlauncher.event.value.HotbarChangeEvent;
import com.movtery.zalithlauncher.feature.MCOptions;
import com.movtery.zalithlauncher.feature.ProfileLanguageSelector;
import com.movtery.zalithlauncher.feature.background.BackgroundManager;
import com.movtery.zalithlauncher.feature.background.BackgroundType;
import com.movtery.zalithlauncher.feature.log.Logging;
import com.movtery.zalithlauncher.feature.recorder.GameRecordingController;
import com.movtery.zalithlauncher.feature.version.Version;
import com.movtery.zalithlauncher.feature.version.VersionInfo;
import com.movtery.zalithlauncher.launch.LaunchGame;
import com.movtery.zalithlauncher.listener.SimpleTextWatcher;
import com.movtery.zalithlauncher.plugins.driver.DriverPluginManager;
import com.movtery.zalithlauncher.renderer.Renderers;
import com.movtery.zalithlauncher.setting.AllSettings;
import com.movtery.zalithlauncher.setting.AllStaticSettings;
import com.movtery.zalithlauncher.task.Task;
import com.movtery.zalithlauncher.task.TaskExecutors;
import com.movtery.zalithlauncher.ui.activity.BaseActivity;
import com.movtery.zalithlauncher.ui.dialog.KeyboardDialog;
import com.movtery.zalithlauncher.ui.dialog.SelectControlsDialog;
import com.movtery.zalithlauncher.ui.dialog.SelectMouseDialog;
import com.movtery.zalithlauncher.ui.fragment.settings.VideoSettingsFragment;
import com.movtery.zalithlauncher.ui.subassembly.adapter.ObjectSpinnerAdapter;
import com.movtery.zalithlauncher.ui.subassembly.hotbar.HotbarType;
import com.movtery.zalithlauncher.ui.subassembly.hotbar.HotbarUtils;
import com.movtery.zalithlauncher.ui.subassembly.menu.ControlMenu;
import com.movtery.zalithlauncher.ui.subassembly.menu.MenuUtils;
import com.movtery.zalithlauncher.ui.subassembly.view.GameMenuViewWrapper;
import com.movtery.zalithlauncher.utils.path.PathManager;
import com.movtery.zalithlauncher.utils.ZHTools;
import com.movtery.zalithlauncher.utils.anim.AnimUtils;
import com.movtery.zalithlauncher.utils.file.FileTools;
import com.movtery.zalithlauncher.utils.stringutils.StringUtils;
import com.skydoves.powerspinner.OnSpinnerItemSelectedListener;

import net.kdt.pojavlaunch.customcontrols.ControlButtonMenuListener;
import net.kdt.pojavlaunch.customcontrols.ControlLayout;
import net.kdt.pojavlaunch.customcontrols.CustomControls;
import net.kdt.pojavlaunch.customcontrols.EditorExitable;
import net.kdt.pojavlaunch.customcontrols.keyboard.LwjglCharSender;
import net.kdt.pojavlaunch.customcontrols.keyboard.TouchCharInput;
import net.kdt.pojavlaunch.customcontrols.mouse.GyroControl;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.services.GameService;

import org.greenrobot.eventbus.EventBus;
import org.lwjgl.glfw.CallbackBridge;

import java.io.File;
import java.io.IOException;

public class MainActivity extends BaseActivity implements ControlButtonMenuListener, EditorExitable, ServiceConnection, ViewTreeObserver.OnGlobalLayoutListener {
    public static volatile ClipboardManager GLOBAL_CLIPBOARD;
    public static final String INTENT_VERSION = "intent_version";

    volatile public static boolean isInputStackCall;

    @SuppressLint("StaticFieldLeak")
    private static ActivityGameBinding binding = null;
    public static TouchCharInput touchCharInput;
    private GameMenuViewWrapper mGameMenuWrapper;
    private GyroControl mGyroControl;
    private KeyboardDialog keyboardDialog;

    private Version minecraftVersion;

    private ViewGameMenuBinding mGameMenuBinding;
    private ViewControlMenuBinding mControlSettingsBinding;
    private MenuSettingsInitListener mMenuSettingsInitListener;
    private com.movtery.zalithlauncher.feature.cloudmenu.CloudMenu mCloudMenu;
    private com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay mVirtualKeyboard;
    boolean isInEditor;

    private SimpleTextWatcher mInputWatcher;
    private final AnimPlayer mInputPreviewAnim = new AnimPlayer();
    boolean isKeyboardVisible = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        minecraftVersion = getIntent().getParcelableExtra(INTENT_VERSION);
        if (minecraftVersion == null) throw new RuntimeException("The game version is not selected!");

        // FPS Boost: rewrite options.txt BEFORE the game starts (Minecraft would overwrite it while running)
        com.movtery.zalithlauncher.feature.fpsboost.FpsBoost.applyForLaunch(
                minecraftVersion.getGameDir(), AllSettings.getFpsBoostPreset().getValue());
        MCOptions.INSTANCE.setup(this, () -> minecraftVersion);
        applyCustomDistances();
        com.movtery.zalithlauncher.feature.voice.MicCleanup.start(this);
        if (AllSettings.getAutoSetGameLanguage().getValue()) {
            ProfileLanguageSelector.setGameLanguage(minecraftVersion, AllSettings.getGameLanguageOverridden().getValue());
        }

        Intent gameServiceIntent = new Intent(this, GameService.class);
        // Start the service a bit early
        ContextCompat.startForegroundService(this, gameServiceIntent);
        initLayout();
        CallbackBridge.addGrabListener(binding.mainTouchpad);
        CallbackBridge.addGrabListener(binding.mainGameRenderView);
        mGyroControl = new GyroControl(this);

        Window window = getWindow();
        // Enabling this on TextureView results in a broken white result
        if(AllSettings.getAlternateSurface().getValue()) window.setBackgroundDrawable(null);
        else window.setBackgroundDrawable(new ColorDrawable(Color.BLACK));

        // Set the sustained performance mode for available APIs
        window.setSustainedPerformanceMode(AllSettings.getSustainedPerformance().getValue());
        // Smooth Mode: highest refresh rate + stable clocks (default ON, can be switched off in the Cloud Menu)
        com.movtery.zalithlauncher.feature.perf.PerfBoost.apply(this);

        // 防止系统息屏
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        ControlLayout controlLayout = binding.mainControlLayout;
        mControlSettingsBinding = ViewControlMenuBinding.inflate(getLayoutInflater());
        new ControlMenu(this, this, mControlSettingsBinding, controlLayout, false);
        mControlSettingsBinding.saveAndExport.setVisibility(View.GONE);

        binding.mainControlLayout.setModifiable(false);

        //Now, attach to the service. The game will only start when this happens, to make sure that we know the right state.
        bindService(gameServiceIntent, this, 0);

        //初始化输入监听器，当输入法遮挡了游戏画面时，将设置这个监听器
        mInputWatcher = s -> binding.inputPreview.setText(s.toString().trim());
        getWindow().getDecorView().getViewTreeObserver().addOnGlobalLayoutListener(this);
    }

    protected void initLayout() {
        binding = ActivityGameBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        mGameMenuWrapper = new GameMenuViewWrapper(this, v -> onClickedMenu(), true);
        touchCharInput = binding.mainTouchCharInput;
        mVirtualKeyboard = new com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay(this, binding.contentFrame);
        com.movtery.zalithlauncher.feature.voice.PubgVoiceChatManager.get(this).initAudioEnhancementOnly(minecraftVersion.getGameDir());
        com.movtery.zalithlauncher.feature.security.CloudIntegrityGuard.verifyOrExit(this);
        com.movtery.zalithlauncher.feature.ban.CloudBanManager.checkAndEnforce(this);

        BackgroundManager.setBackgroundImage(this, BackgroundType.IN_GAME, binding.backgroundView, null);

        keyboardDialog = new KeyboardDialog(this).setShowSpecialButtons(false);

        binding.mainControlLayout.setMenuListener(this);

        binding.mainDrawerOptions.setScrimColor(Color.TRANSPARENT);
        binding.mainDrawerOptions.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);

        try {
            File latestLogFile = new File(PathManager.DIR_GAME_HOME, "latestlog.txt");
            if(!latestLogFile.exists() && !latestLogFile.createNewFile())
                throw new IOException("Failed to create a new log file");
            Logger.begin(latestLogFile.getAbsolutePath());
            // FIXME: is it safe for multi thread?
            GLOBAL_CLIPBOARD = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            binding.mainTouchCharInput.setCharacterSender(new LwjglCharSender());

            Logging.i("RdrDebug","__P_renderer=" + minecraftVersion.getRenderer());
            Renderers.INSTANCE.setCurrentRenderer(this, minecraftVersion.getRenderer(), false);
            DriverPluginManager.setDriverByName(minecraftVersion.getDriver());

            setTitle("Minecraft " + minecraftVersion.getVersionName());

            // Minecraft 1.13+
            JMinecraftVersionList.Version mVersionInfo = Tools.getVersionInfo(minecraftVersion);
            isInputStackCall = mVersionInfo.arguments != null;
            CallbackBridge.nativeSetUseInputStackQueue(isInputStackCall);

            Tools.getDisplayMetrics(this);
            windowWidth = Tools.getDisplayFriendlyRes(currentDisplayMetrics.widthPixels, 1f);
            windowHeight = Tools.getDisplayFriendlyRes(currentDisplayMetrics.heightPixels, 1f);

            // Menu
            mGameMenuBinding = ViewGameMenuBinding.inflate(getLayoutInflater());
            mMenuSettingsInitListener = new MenuSettingsInitListener(mGameMenuBinding);

            binding.mainNavigationView.removeAllViews();
            binding.mainNavigationView.addView(mGameMenuBinding.getRoot());

            binding.mainDrawerOptions.addDrawerListener(mMenuSettingsInitListener);
            binding.mainDrawerOptions.closeDrawers();

            binding.mainGameRenderView.setSurfaceReadyListener(() -> {
                try {
                    // Setup virtual mouse right before launching
                    if (AllSettings.getVirtualMouseStart().getValue()) {
                        binding.mainTouchpad.post(() -> binding.mainTouchpad.switchState());
                    }
                    LaunchGame.runGame(this, minecraftVersion, mVersionInfo);
                } catch (Throwable e) {
                    Tools.showErrorRemote(e);
                }
            });

            binding.mainGameRenderView.setOnRenderingStartedListener(() -> {
                //彻底清除背景图片，确保一些设备不再出现“半透明渲染”的问题
                binding.backgroundView.post(() -> {
                    BackgroundManager.clearBackgroundImage(binding.backgroundView);
                    Logging.i("Rendering Game", "The game rendering has started, " +
                            "and the background image has been cleared to prevent certain issues from occurring.");
                });
            });

            if (AllSettings.getEnableLogOutput().getValue()) binding.mainLoggerView.setVisibilityWithAnim(true);

            String mcInfo = "";
            VersionInfo versionInfo = minecraftVersion.getVersionInfo();
            if (versionInfo != null) {
                mcInfo = versionInfo.getInfoString();
            }
            String tipString = StringUtils.insertNewline(
                    binding.gameTip.getText(),
                    StringUtils.insertSpace(getString(R.string.game_tip_version), minecraftVersion.getVersionName())
            );
            if (!mcInfo.isEmpty()) {
                tipString = StringUtils.insertNewline(tipString, StringUtils.insertSpace(getString(R.string.game_tip_mc_info), mcInfo));
            }
            binding.gameTip.setText(tipString);
            AnimUtils.setVisibilityAnim(binding.gameTip, 1000, true, 300, new AnimUtils.AnimationListener() {
                @Override public void onStart() {}
                @Override public void onEnd() {
                    AnimUtils.setVisibilityAnim(binding.gameTip, 15000, false, 300, null);
                }
            });
        } catch (Throwable e) {
            Tools.showError(this, e, true);
        }
    }

    private void loadControls() {
        try {
            // Load keys
            binding.mainControlLayout.loadLayout(minecraftVersion.getControl());
        } catch(IOException e) {
            try {
                Logging.w("MainActivity", "Unable to load the control file, loading the default now", e);
                binding.mainControlLayout.loadLayout((String) null);
            } catch (IOException ioException) {
                Tools.showError(this, ioException);
            }
        } catch (Throwable th) {
            Tools.showError(this, th);
        }
        mGameMenuWrapper.setVisibility(!binding.mainControlLayout.hasMenuButton());
        binding.mainControlLayout.toggleControlVisible();
    }

    @Override
    public void onAttachedToWindow() {
        LauncherPreferences.computeNotchSize(this);
        loadControls();
    }

    @Override
    public void onResume() {
        super.onResume();
        com.movtery.zalithlauncher.feature.perf.PerfBoost.apply(this);
        if (AllStaticSettings.enableGyro) mGyroControl.enable();
        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_HOVERED, 1);
    }

    @Override
    protected void onPause() {
        mGyroControl.disable();
        if (CallbackBridge.isGrabbing()){
            sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_ESCAPE);
        }
        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_HOVERED, 0);
        super.onPause();
    }

    @Override
    protected void onStart() {
        super.onStart();
        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_VISIBLE, 1);
    }

    @Override
    protected void onStop() {
        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_VISIBLE, 0);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mMenuSettingsInitListener.closeSpinner();
        if (mCloudMenu != null) mCloudMenu.release();
        if (mVirtualKeyboard != null) mVirtualKeyboard.release();
        com.movtery.zalithlauncher.feature.voice.PubgVoiceChatManager.get(this).release();
        com.movtery.zalithlauncher.feature.voice.MicCleanup.stop();
        CallbackBridge.removeGrabListener(binding.mainTouchpad);
        CallbackBridge.removeGrabListener(binding.mainGameRenderView);
        getWindow().getDecorView().getViewTreeObserver().removeOnGlobalLayoutListener(this);
        ContextExecutor.clearActivity();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        mGyroControl.updateOrientation();
        Tools.updateWindowSize(this);
        binding.mainGameRenderView.refreshSize();
        runOnUiThread(() -> binding.mainControlLayout.refreshControlButtonPositions());
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        TaskExecutors.getUIHandler().postDelayed(() -> binding.mainGameRenderView.refreshSize(), 500);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == 1 && resultCode == Activity.RESULT_OK) {
            try {
                binding.mainControlLayout.loadLayout((String) null);
            } catch (IOException e) {
                Logging.e("LoadLayout", Tools.printToString(e));
            }
        }
    }

    @Override
    public boolean shouldIgnoreNotch() {
        return AllSettings.getIgnoreNotch().getValue();
    }

    @Override
    public void onGlobalLayout() {
        Rect rect = new Rect();
        View decorView = getWindow().getDecorView();
        decorView.getWindowVisibleDisplayFrame(rect);

        int screenHeight = decorView.getHeight();
        if (screenHeight * 2 / 3 > rect.bottom) {
            if (!isKeyboardVisible) {
                binding.mainTouchCharInput.addTextChangedListener(mInputWatcher);
                setInputPreview(true);
            }
            isKeyboardVisible = true;
        } else if (isKeyboardVisible) {
            binding.mainTouchCharInput.removeTextChangedListener(mInputWatcher);
            setInputPreview(false);
            isKeyboardVisible = false;
        }
    }

    //使用一个输入预览框来展示用户输入的内容
    private void setInputPreview(boolean show) {
        mInputPreviewAnim.clearEntries();
        mInputPreviewAnim.apply(new AnimPlayer.Entry(binding.inputPreviewLayout, show ? Animations.FadeIn : Animations.FadeOut))
                .setOnStart(() -> binding.inputPreviewLayout.setVisibility(View.VISIBLE))
                .setOnEnd(() -> binding.inputPreviewLayout.setVisibility(show ? View.VISIBLE : View.GONE))
                .start();
    }

    public static void toggleMouse(Context ctx) {
        if (CallbackBridge.isGrabbing()) return;

        if (binding != null) {
            Toast.makeText(ctx, binding.mainTouchpad.switchState()
                            ? R.string.control_mouseon : R.string.control_mouseoff,
                    Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if(isInEditor) {
            if(event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if(event.getAction() == KeyEvent.ACTION_DOWN) binding.mainControlLayout.askToExit(this);
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
        boolean handleEvent;
        if(!(handleEvent = binding.mainGameRenderView.processKeyEvent(event))) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && !binding.mainTouchCharInput.isEnabled()) {
                if(event.getAction() != KeyEvent.ACTION_UP) return true; // We eat it anyway
                sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_ESCAPE);
                return true;
            }
        }
        return handleEvent;
    }

    public static void switchKeyboardState() {
        if (binding != null) binding.mainTouchCharInput.switchKeyboardState();
    }

    private static void setUri(Context context, String input) {
        if(input.startsWith("file:")) {
            int truncLength = 5;
            if(input.startsWith("file://")) truncLength = 7;
            input = input.substring(truncLength);
            Logging.i("MainActivity", input);

            File inputFile = new File(input);
            FileTools.shareFile(context, inputFile);
            Logging.i("In-game Share File/Folder", "Start!");
        } else {
            ZHTools.openLink(context, input, "*/*");
        }
    }

    public static void openLink(String link) {
        Context ctx = binding.mainTouchpad.getContext(); // no more better way to obtain a context statically
        ((Activity)ctx).runOnUiThread(() -> {
            try {
                setUri(ctx, link);
            } catch (Throwable th) {
                Tools.showError(ctx, th);
            }
        });
    }

    public static void querySystemClipboard() {
        TaskExecutors.runInUIThread(()->{
            ClipData clipData = GLOBAL_CLIPBOARD.getPrimaryClip();
            if(clipData == null) {
                AWTInputBridge.nativeClipboardReceived(null, null);
                return;
            }
            ClipData.Item firstClipItem = clipData.getItemAt(0);
            //TODO: coerce to HTML if the clip item is styled
            CharSequence clipItemText = firstClipItem.getText();
            if(clipItemText == null) {
                AWTInputBridge.nativeClipboardReceived(null, null);
                return;
            }
            AWTInputBridge.nativeClipboardReceived(clipItemText.toString(), "plain");
        });
    }

    public static void putClipboardData(String data, String mimeType) {
        TaskExecutors.runInUIThread(()-> {
            ClipData clipData = null;
            switch(mimeType) {
                case "text/plain":
                    clipData = ClipData.newPlainText("AWT Paste", data);
                    break;
                case "text/html":
                    clipData = ClipData.newHtmlText("AWT Paste", data, data);
            }
            if(clipData != null) GLOBAL_CLIPBOARD.setPrimaryClip(clipData);
        });
    }

    @Override
    public void onClickedMenu() {
        DrawerLayout drawerLayout = binding.mainDrawerOptions;
        View navigationView = binding.mainNavigationView;

        boolean open = drawerLayout.isDrawerOpen(navigationView);
        if (open) drawerLayout.closeDrawer(navigationView);
        else drawerLayout.openDrawer(navigationView);

        navigationView.requestLayout();
    }

    @Override
    public void exitEditor() {
        try {
            MainActivity.binding.mainControlLayout.loadLayout((CustomControls)null);
            MainActivity.binding.mainControlLayout.setModifiable(false);
            System.gc();
            MainActivity.binding.mainControlLayout.loadLayout(minecraftVersion.getControl());
            mGameMenuWrapper.setVisibility(!binding.mainControlLayout.hasMenuButton());
        } catch (IOException e) {
            Tools.showError(this,e);
        }
        binding.mainNavigationView.removeAllViews();
        binding.mainNavigationView.addView(mGameMenuBinding.getRoot());
        isInEditor = false;
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        binding.mainGameRenderView.start(GameService.isActive(), binding.mainTouchpad);
        GameService.setActive(true);
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {

    }

    /*
     * Android 14 (or some devices, at least) seems to dispatch the the captured mouse events as trackball events
     * due to a bug(?) somewhere(????)
     */
    private boolean checkCaptureDispatchConditions(MotionEvent event) {
        int eventSource = event.getSource();
        // On my device, the mouse sends events as a relative mouse device.
        // Not comparing with == here because apparently `eventSource` is a mask that can
        // sometimes indicate multiple sources, like in the case of InputDevice.SOURCE_TOUCHPAD
        // (which is *also* an InputDevice.SOURCE_MOUSE when controlling a cursor)
        return (eventSource & InputDevice.SOURCE_MOUSE_RELATIVE) != 0 ||
                (eventSource & InputDevice.SOURCE_MOUSE) != 0;
    }

    @Override
    public boolean dispatchTrackballEvent(MotionEvent ev) {
        if(checkCaptureDispatchConditions(ev))
            return binding.mainGameRenderView.dispatchCapturedPointerEvent(ev);
        else return super.dispatchTrackballEvent(ev);
    }

    /** Render / simulation distance above the 32-chunk slider limit, written into options.txt before the game starts. */
    private void applyCustomDistances() {
        try {
            int render = AllSettings.getCustomRenderDistance().getValue();
            int simulation = AllSettings.getCustomSimulationDistance().getValue();
            if (render <= 0 && simulation <= 0) return;
            if (render > 0) MCOptions.INSTANCE.set("renderDistance", String.valueOf(render));
            if (simulation > 0) MCOptions.INSTANCE.set("simulationDistance", String.valueOf(simulation));
            MCOptions.INSTANCE.save();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            com.movtery.zalithlauncher.feature.perf.PerfBoost.onTouchDown(getWindow(), ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    // quick action buttons that live in the gear (side) menu
    private TextView mQuickRecord, mQuickReplay, mQuickClip;

    private com.movtery.zalithlauncher.feature.cloudmenu.CloudMenu getCloudMenu() {
        if (mCloudMenu == null) {
            mCloudMenu = new com.movtery.zalithlauncher.feature.cloudmenu.CloudMenu(
                    this,
                    () -> binding.mainGameRenderView.mSurface,
                    () -> mGameMenuWrapper.refreshSettingsState(),
                    () -> binding.mainControlLayout,
                    () -> minecraftVersion.getGameDir(),
                    () -> minecraftVersion.getVersionName()
            );
            mCloudMenu.attachQuickButtons(mQuickRecord, mQuickReplay, mQuickClip);
            mCloudMenu.setVirtualKeyboardAction(() -> { if (mVirtualKeyboard != null) mVirtualKeyboard.showSettingsDialog(); });
        }
        return mCloudMenu;
    }

    private void onOpenCloudMenu() {
        binding.mainDrawerOptions.closeDrawers();
        getCloudMenu().show();
    }

    private class MenuSettingsInitListener implements View.OnClickListener, SeekBar.OnSeekBarChangeListener, CompoundButton.OnCheckedChangeListener, OnSpinnerItemSelectedListener<HotbarType>, DrawerLayout.DrawerListener {
        private final ViewGameMenuBinding binding;

        public MenuSettingsInitListener(ViewGameMenuBinding binding) {
            this.binding = binding;
            //初始化状态
            this.binding.hotbarWidth.setMax(currentDisplayMetrics.widthPixels / 2);
            this.binding.hotbarHeight.setMax(currentDisplayMetrics.heightPixels / 2);

            //初始化Seekbar的值
            MenuUtils.initSeekBarValue(this.binding.resolutionScaler, AllSettings.getResolutionRatio().getValue(), this.binding.resolutionScalerValue, "%");
            binding.resolutionScalerPreview.setText(VideoSettingsFragment.getResolutionRatioPreview(getResources(), AllSettings.getResolutionRatio().getValue()));
            MenuUtils.initSeekBarValue(this.binding.timeLongPressTrigger, AllSettings.getTimeLongPressTrigger().getValue(), this.binding.timeLongPressTriggerValue, "ms");
            MenuUtils.initSeekBarValue(this.binding.mouseSpeed, AllSettings.getMouseSpeed().getValue(), this.binding.mouseSpeedValue, "%");
            MenuUtils.initSeekBarValue(this.binding.gyroSensitivity, AllSettings.getGyroSensitivity().getValue(), this.binding.gyroSensitivityValue, "%");
            MenuUtils.initSeekBarValue(this.binding.hotbarHeight, AllSettings.getHotbarHeight().getValue().getValue(), this.binding.hotbarHeightValue, "px");
            MenuUtils.initSeekBarValue(this.binding.hotbarWidth, AllSettings.getHotbarWidth().getValue().getValue(), this.binding.hotbarWidthValue, "px");

            //初始化Switch的状态
            this.binding.openMemoryInfo.setChecked(AllSettings.getGameMenuShowMemory().getValue());
            this.binding.openFpsInfo.setChecked(AllSettings.getGameMenuShowFPS().getValue());
            this.binding.disableGestures.setChecked(AllSettings.getDisableGestures().getValue());
            this.binding.disableDoubleTap.setChecked(AllSettings.getDisableDoubleTap().getValue());
            this.binding.enableGyro.setChecked(AllSettings.getEnableGyro().getValue());
            this.binding.gyroInvertX.setChecked(AllSettings.getGyroInvertX().getValue());
            this.binding.gyroInvertY.setChecked(AllSettings.getGyroInvertY().getValue());

            refreshLayoutVisible(this.binding.timeLongPressTriggerLayout, !AllSettings.getDisableGestures().getValue());
            refreshLayoutVisible(this.binding.gyroLayout, AllSettings.getEnableGyro().getValue());

            //初始化点击事件
            this.binding.forceClose.setOnClickListener(this);
            this.binding.logOutput.setOnClickListener(this);
            this.binding.sendCustomKey.setOnClickListener(this);
            this.binding.cloudMenuButton.setOnClickListener(this);
            mQuickRecord = this.binding.quickRecord;
            mQuickReplay = this.binding.quickReplayToggle;
            mQuickClip = this.binding.quickSaveClip;
            this.binding.quickRecord.setOnClickListener(this);
            this.binding.quickReplayToggle.setOnClickListener(this);
            this.binding.quickSaveClip.setOnClickListener(this);
            this.binding.quickAutoHighlight.setOnClickListener(this);
            this.binding.quickClips.setOnClickListener(this);
            this.binding.quickVirtualKeyboard.setOnClickListener(this);
            this.binding.quickSwitchAccount.setOnClickListener(this);
            this.binding.openMemoryInfo.setOnCheckedChangeListener(this);
            this.binding.openMemoryInfoLayout.setOnClickListener(this);
            this.binding.openFpsInfo.setOnCheckedChangeListener(this);
            this.binding.openFpsInfoLayout.setOnClickListener(this);

            this.binding.resolutionScaler.setOnSeekBarChangeListener(this);
            this.binding.resolutionScalerRemove.setOnClickListener(this);
            this.binding.resolutionScalerAdd.setOnClickListener(this);

            this.binding.disableGestures.setOnCheckedChangeListener(this);
            this.binding.disableGesturesLayout.setOnClickListener(this);

            this.binding.disableDoubleTap.setOnCheckedChangeListener(this);
            this.binding.disableDoubleTapLayout.setOnClickListener(this);

            this.binding.timeLongPressTrigger.setOnSeekBarChangeListener(this);
            this.binding.timeLongPressTriggerRemove.setOnClickListener(this);
            this.binding.timeLongPressTriggerAdd.setOnClickListener(this);

            this.binding.mouseSpeed.setOnSeekBarChangeListener(this);
            this.binding.mouseSpeedRemove.setOnClickListener(this);
            this.binding.mouseSpeedAdd.setOnClickListener(this);

            this.binding.customMouse.setOnClickListener(this);
            this.binding.replacementCustomcontrol.setOnClickListener(this);
            this.binding.editControl.setOnClickListener(this);

            this.binding.enableGyro.setOnCheckedChangeListener(this);
            this.binding.enableGyroLayout.setOnClickListener(this);

            this.binding.gyroSensitivity.setOnSeekBarChangeListener(this);
            this.binding.gyroSensitivityRemove.setOnClickListener(this);
            this.binding.gyroSensitivityAdd.setOnClickListener(this);

            this.binding.gyroInvertX.setOnCheckedChangeListener(this);
            this.binding.gyroInvertXLayout.setOnClickListener(this);

            this.binding.gyroInvertY.setOnCheckedChangeListener(this);
            this.binding.gyroInvertYLayout.setOnClickListener(this);

            ObjectSpinnerAdapter<HotbarType> hotbarTypeAdapter = new ObjectSpinnerAdapter<>(
                    this.binding.hotbarType,
                    hotbarType -> getString(hotbarType.getNameId())
            );
            hotbarTypeAdapter.setItems(HotbarType.getEntries());
            this.binding.hotbarType.setSpinnerAdapter(hotbarTypeAdapter);
            this.binding.hotbarType.setIsFocusable(true);
            this.binding.hotbarType.setOnSpinnerItemSelectedListener(this);
            this.binding.hotbarType.selectItemByIndex(HotbarUtils.getCurrentTypeIndex());

            this.binding.hotbarHeight.setOnSeekBarChangeListener(this);
            this.binding.hotbarHeightRemove.setOnClickListener(this);
            this.binding.hotbarHeightAdd.setOnClickListener(this);

            this.binding.hotbarWidth.setOnSeekBarChangeListener(this);
            this.binding.hotbarWidthRemove.setOnClickListener(this);
            this.binding.hotbarWidthAdd.setOnClickListener(this);
        }

        private void dialogSendCustomKey() {
            keyboardDialog.setOnMultiKeycodeSelectListener(selectedKeycodes -> {
                //模拟同时按下，同时松开按键
                Task.runTask(() -> {
                    selectedKeycodes.forEach(keycode -> sendKeyPress(keycode, true));
                    return null;
                }).ended(a -> {
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException ignore) {
                    }
                    selectedKeycodes.forEach(keycode -> sendKeyPress(keycode, false));
                }).execute();
            }).show();
        }

        private void sendKeyPress(int keycode, boolean isDown) {
            System.out.println("Test keycode: " + keycode);
            int lwjglKeycode = EfficientAndroidLWJGLKeycode.getValueByIndex(keycode);
            System.out.println("Test lwjglKeycode: " + lwjglKeycode);
            if (keycode >= LwjglGlfwKeycode.GLFW_KEY_UNKNOWN) {
                CallbackBridge.sendKeyPress(lwjglKeycode, CallbackBridge.getCurrentMods(), isDown);
                CallbackBridge.setModifiers(lwjglKeycode, isDown);
            }
        }

        private void replacementCustomControls() {
            SelectControlsDialog dialog = new SelectControlsDialog(MainActivity.this, file -> {
                try {
                    MainActivity.binding.mainControlLayout.loadLayout(file.getAbsolutePath());
                    //刷新：是否隐藏菜单按钮
                    mGameMenuWrapper.setVisibility(!MainActivity.binding.mainControlLayout.hasMenuButton());
                } catch (IOException ignored) {}
            });
            dialog.setTitleText(R.string.replacement_customcontrol);
            dialog.show();
        }

        private void openCustomControls() {
            MainActivity.binding.mainControlLayout.setModifiable(true);
            MainActivity.binding.mainNavigationView.removeAllViews();
            MainActivity.binding.mainNavigationView.addView(mControlSettingsBinding.getRoot());
            mGameMenuWrapper.setVisibility(true);
            isInEditor = true;
        }

        @Override public void onClick(View v) {
            if (v == binding.forceClose) ZHTools.dialogForceClose(MainActivity.this);
            else if (v == binding.logOutput) MainActivity.binding.mainLoggerView.toggleViewWithAnim();
            else if (v == binding.sendCustomKey) dialogSendCustomKey();
            else if (v == binding.cloudMenuButton) onOpenCloudMenu();
            else if (v == binding.quickRecord) { MainActivity.binding.mainDrawerOptions.closeDrawers(); getCloudMenu().quickToggleRecording(); }
            else if (v == binding.quickReplayToggle) { MainActivity.binding.mainDrawerOptions.closeDrawers(); getCloudMenu().quickToggleReplayBuffer(); }
            else if (v == binding.quickClips) { MainActivity.binding.mainDrawerOptions.closeDrawers(); new com.movtery.zalithlauncher.feature.recorder.ClipsDialog(MainActivity.this).show(); }
            else if (v == binding.quickVirtualKeyboard) { MainActivity.binding.mainDrawerOptions.closeDrawers(); if (mVirtualKeyboard != null) mVirtualKeyboard.toggleVisible(); }
            else if (v == binding.quickSwitchAccount) { MainActivity.binding.mainDrawerOptions.closeDrawers(); showInGameAccountSwitcher(); }
            else if (v == binding.quickSaveClip) { MainActivity.binding.mainDrawerOptions.closeDrawers(); getCloudMenu().quickSaveClip(); }
            else if (v == binding.quickAutoHighlight) { MainActivity.binding.mainDrawerOptions.closeDrawers(); getCloudMenu().quickToggleAutoHighlight(); }
            else if (v == binding.openMemoryInfoLayout) MenuUtils.toggleSwitchState(binding.openMemoryInfo);
            else if (v == binding.openFpsInfoLayout) MenuUtils.toggleSwitchState(binding.openFpsInfo);
            else if (v == binding.resolutionScalerRemove) MenuUtils.adjustSeekbar(binding.resolutionScaler, -1);
            else if (v == binding.resolutionScalerAdd) MenuUtils.adjustSeekbar(binding.resolutionScaler, 1);
            else if (v == binding.disableGesturesLayout) MenuUtils.toggleSwitchState(binding.disableGestures);
            else if (v == binding.disableDoubleTapLayout) MenuUtils.toggleSwitchState(binding.disableDoubleTap);
            else if (v == binding.timeLongPressTriggerRemove) MenuUtils.adjustSeekbar(binding.timeLongPressTrigger, -1);
            else if (v == binding.timeLongPressTriggerAdd) MenuUtils.adjustSeekbar(binding.timeLongPressTrigger, 1);
            else if (v == binding.mouseSpeedRemove) MenuUtils.adjustSeekbar(binding.mouseSpeed, -1);
            else if (v == binding.mouseSpeedAdd) MenuUtils.adjustSeekbar(binding.mouseSpeed, 1);
            else if (v == binding.customMouse) new SelectMouseDialog(MainActivity.this, () -> MainActivity.binding.mainTouchpad.updateMouseDrawable()).show();
            else if (v == binding.replacementCustomcontrol) replacementCustomControls();
            else if (v == binding.editControl) openCustomControls();
            else if (v == binding.enableGyroLayout) MenuUtils.toggleSwitchState(binding.enableGyro);
            else if (v == binding.gyroSensitivityRemove) MenuUtils.adjustSeekbar(binding.gyroSensitivity, -1);
            else if (v == binding.gyroSensitivityAdd) MenuUtils.adjustSeekbar(binding.gyroSensitivity, 1);
            else if (v == binding.gyroInvertXLayout) MenuUtils.toggleSwitchState(binding.gyroInvertX);
            else if (v == binding.gyroInvertYLayout) MenuUtils.toggleSwitchState(binding.gyroInvertY);
            else if (v == binding.hotbarWidthRemove) MenuUtils.adjustSeekbar(binding.hotbarWidth, -1);
            else if (v == binding.hotbarWidthAdd) MenuUtils.adjustSeekbar(binding.hotbarWidth, 1);
            else if (v == binding.hotbarHeightRemove) MenuUtils.adjustSeekbar(binding.hotbarHeight, -1);
            else if (v == binding.hotbarHeightAdd) MenuUtils.adjustSeekbar(binding.hotbarHeight, 1);
        }

        @Override
        @SuppressLint("SetTextI18n")
        public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
            updateSeekbarValue(s, !fromUser);
        }
        @Override public void onStartTrackingTouch(SeekBar s) {}
        @Override public void onStopTrackingTouch(SeekBar s) {
            updateSeekbarValue(s, true);
        }

        private void updateSeekbarValue(SeekBar seekbar, boolean saveValue) {
            int progress = seekbar == null ? 0 : seekbar.getProgress();

            if (seekbar == binding.resolutionScaler) {
                if (saveValue) AllSettings.getResolutionRatio().put(progress).save();

                MenuUtils.updateSeekbarValue(progress, binding.resolutionScalerValue, "%");
                binding.resolutionScalerPreview.setText(VideoSettingsFragment.getResolutionRatioPreview(getResources(), progress));

                AllStaticSettings.scaleFactor = progress / 100f;
                MainActivity.binding.mainGameRenderView.refreshSize();
            } else if (seekbar == binding.timeLongPressTrigger) {
                if (saveValue) AllSettings.getTimeLongPressTrigger().put(progress).save();

                MenuUtils.updateSeekbarValue(progress, binding.timeLongPressTriggerValue, "ms");
                AllStaticSettings.timeLongPressTrigger = progress;
            } else if (seekbar == binding.mouseSpeed) {
                if (saveValue) AllSettings.getMouseSpeed().put(progress).save();

                MenuUtils.updateSeekbarValue(progress, binding.mouseSpeedValue, "%");
            } else if (seekbar == binding.gyroSensitivity) {
                if (saveValue) AllSettings.getGyroSensitivity().put(progress).save();

                MenuUtils.updateSeekbarValue(progress, binding.gyroSensitivityValue, "%");
                AllStaticSettings.gyroSensitivity = progress;
            } else if (seekbar == binding.hotbarWidth) {
                if (saveValue) AllSettings.getHotbarWidth().getValue().put(progress).save();

                MenuUtils.updateSeekbarValue(progress, binding.hotbarWidthValue, "px");
                EventBus.getDefault().post(new HotbarChangeEvent(progress, binding.hotbarHeight.getProgress()));
            } else if (seekbar == binding.hotbarHeight) {
                if (saveValue) AllSettings.getHotbarHeight().getValue().put(progress).save();

                MenuUtils.updateSeekbarValue(progress, binding.hotbarHeightValue, "px");
                EventBus.getDefault().post(new HotbarChangeEvent(binding.hotbarWidth.getProgress(), progress));
            }
        }

        @Override public void onCheckedChanged(CompoundButton v, boolean isChecked) {
            if (v == binding.openMemoryInfo) {
                AllSettings.getGameMenuShowMemory().put(isChecked).save();
                mGameMenuWrapper.refreshSettingsState();
            } else if (v == binding.openFpsInfo) {
                AllSettings.getGameMenuShowFPS().put(isChecked).save();
                mGameMenuWrapper.refreshSettingsState();
            } else if (v == binding.disableGestures) {
                refreshLayoutVisible(binding.timeLongPressTriggerLayout, !isChecked);
                AllSettings.getDisableGestures().put(isChecked).save();
            } else if (v == binding.disableDoubleTap) {
                AllSettings.getDisableDoubleTap().put(isChecked).save();
                AllStaticSettings.disableDoubleTap = isChecked;
            } else if (v == binding.enableGyro) {
                refreshLayoutVisible(binding.gyroLayout, isChecked);
                AllSettings.getEnableGyro().put(isChecked).save();
                //刷新陀螺仪的启用状态
                AllStaticSettings.enableGyro = isChecked;
                mGyroControl.updateOrientation();
                if (isChecked) mGyroControl.enable();
                else mGyroControl.disable();
            } else if (v == binding.gyroInvertX) {
                AllSettings.getGyroInvertX().put(isChecked).save();
                AllStaticSettings.gyroInvertX = isChecked;
            } else if (v == binding.gyroInvertY) {
                AllSettings.getGyroInvertY().put(isChecked).save();
                AllStaticSettings.gyroInvertY = isChecked;
            }
        }

        /**
         * 刷新View的可见状态
         */
        private void refreshLayoutVisible(View view, boolean visible) {
            view.setVisibility(visible ? View.VISIBLE : View.GONE);
        }

        @Override public void onItemSelected(int i, @Nullable HotbarType t, int i1, HotbarType t1) {
            if (t1 == HotbarType.AUTO) {
                binding.hotbarWidthLayout.setVisibility(View.GONE);
                binding.hotbarHeightLayout.setVisibility(View.GONE);
            } else if (t1 == HotbarType.MANUALLY) {
                binding.hotbarWidthLayout.setVisibility(View.VISIBLE);
                binding.hotbarHeightLayout.setVisibility(View.VISIBLE);
                binding.hotbarWidth.setProgress(AllSettings.getHotbarWidth().getValue().getValue());
                binding.hotbarHeight.setProgress(AllSettings.getHotbarHeight().getValue().getValue());
            }

            AllSettings.getHotbarType().put(t1.getValueName()).save();
            EventBus.getDefault().post(new RefreshHotbarEvent());
        }
        @Override public void onDrawerSlide(@NonNull View drawerView, float slideOffset) {}
        @Override public void onDrawerOpened(@NonNull View drawerView) {}
        @Override public void onDrawerClosed(@NonNull View drawerView) {}
        @Override public void onDrawerStateChanged(int newState) {
            //需要在菜单状态改变的时候，关闭Hotbar类型的Spinner，这个库并没有自动关闭的功能，所以需要这么做
            //关掉！关掉！一定要关掉！
            closeSpinner();
        }

        public void closeSpinner() {
            binding.hotbarType.dismiss();
        }
    }

    private android.widget.Button themedAccBtn(String text, int accent, boolean filled) {
        int dp = com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 1);
        android.widget.Button b = new android.widget.Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(android.graphics.Color.WHITE);
        b.setTextSize(12);
        b.setTypeface(null, android.graphics.Typeface.BOLD);
        b.setBackground(filled
                ? com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.accentButton(this, accent, 10)
                : com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(this, accent, 10, true));
        b.setPadding(12 * dp, 6 * dp, 12 * dp, 6 * dp);
        b.setMinimumHeight(32 * dp);
        b.setMinimumWidth(0);
        return b;
    }

    private void showInGameAccountSwitcher() {
        try {
            int accent = com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(this);
            int pad = com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 16);
            int dp8 = com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 8);

            android.widget.LinearLayout root = new android.widget.LinearLayout(this);
            root.setOrientation(android.widget.LinearLayout.VERTICAL);
            root.setPadding(pad, pad, pad, pad);
            root.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(this, accent, 16, true));

            android.widget.LinearLayout header = new android.widget.LinearLayout(this);
            header.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            header.setGravity(android.view.Gravity.CENTER_VERTICAL);
            header.setPadding(0, 0, 0, dp8);

            android.widget.TextView titleTv = new android.widget.TextView(this);
            titleTv.setText(getString(R.string.game_menu_switch_account));
            titleTv.setTextColor(android.graphics.Color.WHITE);
            titleTv.setTextSize(17);
            titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
            header.addView(titleTv, new android.widget.LinearLayout.LayoutParams(
                    0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            final androidx.appcompat.app.AlertDialog[] dlgRef = new androidx.appcompat.app.AlertDialog[1];

            android.widget.Button skinsBtn = themedAccBtn("3D Skins", accent, false);
            skinsBtn.setOnClickListener(v -> {
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                new com.movtery.zalithlauncher.utils.skin.SkinManagerDialog(this, null).show();
            });
            android.widget.LinearLayout.LayoutParams slp = new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.setMargins(0, 0, dp8, 0);
            header.addView(skinsBtn, slp);

            android.widget.Button addBtn = themedAccBtn("+ Add", accent, true);
            addBtn.setOnClickListener(v -> {
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                showInGameAddAccountDialog();
            });
            android.widget.LinearLayout.LayoutParams alp = new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.setMargins(0, 0, dp8, 0);
            header.addView(addBtn, alp);

            android.widget.Button closeBtn = themedAccBtn("✕", accent, false);
            closeBtn.setOnClickListener(v -> { if (dlgRef[0] != null) dlgRef[0].dismiss(); });
            header.addView(closeBtn);
            root.addView(header);

            android.widget.ScrollView scroll = new android.widget.ScrollView(this);
            android.widget.LinearLayout list = new android.widget.LinearLayout(this);
            list.setOrientation(android.widget.LinearLayout.VERTICAL);
            scroll.addView(list);
            root.addView(scroll, new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 240)));

            java.util.List<net.kdt.pojavlaunch.value.MinecraftAccount> accounts =
                    com.movtery.zalithlauncher.feature.accounts.AccountsManager.INSTANCE.getAllAccounts();
            net.kdt.pojavlaunch.value.MinecraftAccount current =
                    com.movtery.zalithlauncher.feature.accounts.AccountsManager.INSTANCE.getCurrentAccount();

            if (accounts == null || accounts.isEmpty()) {
                android.widget.TextView empty = new android.widget.TextView(this);
                empty.setText("No saved accounts yet. Tap + Add to create one.");
                empty.setTextColor(0xFFB0B8C4);
                empty.setGravity(android.view.Gravity.CENTER);
                empty.setPadding(pad, pad, pad, pad);
                list.addView(empty);
            } else {
                int avSize = com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 36);
                for (net.kdt.pojavlaunch.value.MinecraftAccount acc : accounts) {
                    boolean isCur = current != null && acc.getUniqueUUID().equals(current.getUniqueUUID());
                    android.widget.LinearLayout row = new android.widget.LinearLayout(this);
                    row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                    row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                    row.setPadding(dp8 + 4, dp8, dp8 + 4, dp8);
                    row.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(this, accent, 12, isCur));
                    android.widget.LinearLayout.LayoutParams rlp = new android.widget.LinearLayout.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.setMargins(0, 0, 0, dp8);
                    row.setLayoutParams(rlp);

                    android.widget.ImageView avatar = new android.widget.ImageView(this);
                    try {
                        avatar.setImageDrawable(com.movtery.zalithlauncher.utils.skin.SkinLoader.getAvatarDrawable(this, acc, avSize));
                    } catch (Throwable ignored) {}
                    android.widget.LinearLayout.LayoutParams avLp = new android.widget.LinearLayout.LayoutParams(avSize, avSize);
                    avLp.setMargins(0, 0, dp8 + 2, 0);
                    row.addView(avatar, avLp);

                    android.widget.LinearLayout info = new android.widget.LinearLayout(this);
                    info.setOrientation(android.widget.LinearLayout.VERTICAL);
                    android.widget.TextView nameTv = new android.widget.TextView(this);
                    nameTv.setText(acc.username);
                    nameTv.setTextColor(android.graphics.Color.WHITE);
                    nameTv.setTextSize(14);
                    nameTv.setTypeface(null, android.graphics.Typeface.BOLD);
                    info.addView(nameTv);

                    android.widget.TextView typeTv = new android.widget.TextView(this);
                    String kind = acc.accountType != null && !acc.accountType.isEmpty() ? acc.accountType : "Local";
                    typeTv.setText(kind);
                    typeTv.setTextColor(0xFFA0AABB);
                    typeTv.setTextSize(11);
                    info.addView(typeTv);
                    row.addView(info, new android.widget.LinearLayout.LayoutParams(
                            0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    if (isCur) {
                        android.widget.TextView badge = new android.widget.TextView(this);
                        badge.setText("ACTIVE");
                        badge.setTextColor(android.graphics.Color.WHITE);
                        badge.setTextSize(10);
                        badge.setTypeface(null, android.graphics.Typeface.BOLD);
                        badge.setPadding(dp8, 4, dp8, 4);
                        badge.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.accentButton(this, accent, 8));
                        row.addView(badge);
                    }

                    row.setOnClickListener(v -> {
                        if (dlgRef[0] != null) dlgRef[0].dismiss();
                        com.movtery.zalithlauncher.feature.accounts.AccountsManager.INSTANCE.setCurrentAccount(acc);
                        showThemedRestartPrompt(acc.username);
                    });
                    list.addView(row);
                }
            }

            dlgRef[0] = new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setView(root)
                    .create();
            dlgRef[0].show();
            if (dlgRef[0].getWindow() != null) {
                dlgRef[0].getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            }
        } catch (Throwable e) {
            Tools.showError(this, e);
        }
    }

    private void showInGameAddAccountDialog() {
        try {
            int accent = com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(this);
            int pad = com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 16);
            int dp8 = com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 8);

            android.widget.LinearLayout root = new android.widget.LinearLayout(this);
            root.setOrientation(android.widget.LinearLayout.VERTICAL);
            root.setPadding(pad, pad, pad, pad);
            root.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(this, accent, 16, true));

            android.widget.TextView titleTv = new android.widget.TextView(this);
            titleTv.setText("Add Local Account");
            titleTv.setTextColor(android.graphics.Color.WHITE);
            titleTv.setTextSize(16);
            titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
            titleTv.setPadding(0, 0, 0, dp8);
            root.addView(titleTv);

            android.widget.EditText nameInput = new android.widget.EditText(this);
            nameInput.setHint("Enter username...");
            nameInput.setHintTextColor(0xFF8C96A4);
            nameInput.setTextColor(android.graphics.Color.WHITE);
            nameInput.setSingleLine(true);
            nameInput.setPadding(dp8 + 4, dp8 + 2, dp8 + 4, dp8 + 2);
            nameInput.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(this, accent, 10, false));
            root.addView(nameInput);

            android.widget.LinearLayout btnRow = new android.widget.LinearLayout(this);
            btnRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            btnRow.setGravity(android.view.Gravity.END);
            btnRow.setPadding(0, dp8 + 4, 0, 0);

            final androidx.appcompat.app.AlertDialog[] dlgRef = new androidx.appcompat.app.AlertDialog[1];

            android.widget.Button cancelBtn = themedAccBtn(getString(android.R.string.cancel), accent, false);
            cancelBtn.setOnClickListener(v -> { if (dlgRef[0] != null) dlgRef[0].dismiss(); });
            android.widget.LinearLayout.LayoutParams clp = new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, dp8, 0);
            btnRow.addView(cancelBtn, clp);

            android.widget.Button createBtn = themedAccBtn("Create & Switch", accent, true);
            createBtn.setOnClickListener(v -> {
                String name = nameInput.getText().toString().trim();
                if (name.isEmpty()) {
                    android.widget.Toast.makeText(this, "Enter a valid username", android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    net.kdt.pojavlaunch.value.MinecraftAccount acc = new net.kdt.pojavlaunch.value.MinecraftAccount();
                    acc.username = name;
                    acc.accountType = "Local";
                    acc.accessToken = "0";
                    acc.clientToken = java.util.UUID.randomUUID().toString();
                    acc.profileId = java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
                    acc.save();
                    com.movtery.zalithlauncher.feature.accounts.AccountsManager.INSTANCE.reload();
                    com.movtery.zalithlauncher.feature.accounts.AccountsManager.INSTANCE.setCurrentAccount(acc);
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                    showThemedRestartPrompt(acc.username);
                } catch (Throwable ex) {
                    Tools.showError(this, ex);
                }
            });
            btnRow.addView(createBtn);
            root.addView(btnRow);

            dlgRef[0] = new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setView(root)
                    .create();
            dlgRef[0].show();
            if (dlgRef[0].getWindow() != null) {
                dlgRef[0].getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            }
        } catch (Throwable e) {
            Tools.showError(this, e);
        }
    }

    private void showThemedRestartPrompt(String username) {
        int accent = com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(this);
        int pad = com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 16);
        int dp8 = com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.dp(this, 8);

        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(this, accent, 16, true));

        android.widget.TextView titleTv = new android.widget.TextView(this);
        titleTv.setText(username);
        titleTv.setTextColor(android.graphics.Color.WHITE);
        titleTv.setTextSize(16);
        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(titleTv);

        android.widget.TextView msgTv = new android.widget.TextView(this);
        msgTv.setText("Account switched! Restart launcher/game now to load into " + username + "?");
        msgTv.setTextColor(0xFFD0D5DD);
        msgTv.setTextSize(13);
        msgTv.setPadding(0, dp8, 0, dp8 + 4);
        root.addView(msgTv);

        android.widget.LinearLayout btnRow = new android.widget.LinearLayout(this);
        btnRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        btnRow.setGravity(android.view.Gravity.END);

        final androidx.appcompat.app.AlertDialog[] dlgRef = new androidx.appcompat.app.AlertDialog[1];

        android.widget.Button laterBtn = themedAccBtn("Later", accent, false);
        laterBtn.setOnClickListener(v -> { if (dlgRef[0] != null) dlgRef[0].dismiss(); });
        android.widget.LinearLayout.LayoutParams llp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.setMargins(0, 0, dp8, 0);
        btnRow.addView(laterBtn, llp);

        android.widget.Button restartBtn = themedAccBtn("Restart Now", accent, true);
        restartBtn.setOnClickListener(v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            android.content.Intent intent = new android.content.Intent(this, com.movtery.zalithlauncher.ui.activity.SplashActivity.class);
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            ZHTools.killProcess();
        });
        btnRow.addView(restartBtn);
        root.addView(btnRow);

        dlgRef[0] = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setView(root)
                .create();
        dlgRef[0].show();
        if (dlgRef[0].getWindow() != null) {
            dlgRef[0].getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
    }

}
