package net.kdt.pojavlaunch.customcontrols.buttons;

import static net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_UNKNOWN;
import static org.lwjgl.glfw.CallbackBridge.sendKeyPress;
import static org.lwjgl.glfw.CallbackBridge.sendMouseButton;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.setting.AllSettings;

import net.kdt.pojavlaunch.LwjglGlfwKeycode;
import net.kdt.pojavlaunch.MainActivity;
import net.kdt.pojavlaunch.customcontrols.ControlData;
import net.kdt.pojavlaunch.customcontrols.ControlLayout;
import net.kdt.pojavlaunch.customcontrols.handleview.EditControlPopup;

import org.lwjgl.glfw.CallbackBridge;

@SuppressLint({"ViewConstructor", "AppCompatCustomView"})
public class ControlButton extends TextView implements ControlInterface {
    private final Paint mRectPaint = new Paint();
    protected ControlData mProperties;
    private final ControlLayout mControlLayout;

    /* Cache value from the ControlData radius for drawing purposes */
    private float mComputedRadius;

    protected boolean mIsToggled = false;
    protected boolean mIsPointerOutOfBounds = false;
    private final android.os.Handler mRepeatHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean mAutoRepeatActive = false;
    private final Runnable mRepeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (!mAutoRepeatActive || !isAttachedToWindow()) {
                stopAutoRepeat();
                return;
            }
            fireAutoRepeatPulse();
            int interval = (mProperties != null && mProperties.actionSpeedMs > 0)
                    ? Math.max(40, mProperties.actionSpeedMs)
                    : 90;
            mRepeatHandler.postDelayed(this, interval);
        }
    };

    public ControlButton(ControlLayout layout, ControlData properties) {
        super(layout.getContext());
        mControlLayout = layout;
        setGravity(Gravity.CENTER);
        setAllCaps(AllSettings.getButtonAllCaps().getValue());
        setTextColor(Color.WHITE);
        setPadding(4, 4, 4, 4);
        setTextSize(14); // Nullify the default size setting
        setOutlineProvider(null); // Disable shadow casting, removing one drawing pass

        //setOnLongClickListener(this);

        //When a button is created, the width/height has yet to be processed to fit the scaling.
        setProperties(preProcessProperties(properties, layout));

        injectBehaviors();
    }

    @Override
    public View getControlView() {return this;}

    public ControlData getProperties() {
        return mProperties;
    }

    public void setProperties(ControlData properties, boolean changePos) {
        properties.ensureKeycodeSlots(); // old layouts only have 4 slots
        mProperties = properties;
        ControlInterface.super.setProperties(properties, changePos);
        mComputedRadius = ControlInterface.super.computeCornerRadius(mProperties.cornerRadius);

        if (mProperties.isToggle) {
            //For the toggle layer
            final TypedValue value = new TypedValue();
            getContext().getTheme().resolveAttribute(R.attr.colorAccent, value, true);
            mRectPaint.setColor(value.data);
            mRectPaint.setAlpha(128);
        } else {
            mRectPaint.setColor(Color.WHITE);
            mRectPaint.setAlpha(60);
        }

        setText(properties.name);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mIsToggled || (!mProperties.isToggle && isActivated()))
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), mComputedRadius, mComputedRadius, mRectPaint);
    }


    public void loadEditValues(EditControlPopup editControlPopup){
        editControlPopup.loadValues(getProperties());
    }

    /** Add another instance of the ControlButton to the parent layout */
    public void cloneButton(){
        ControlData cloneData = new ControlData(getProperties());
        cloneData.dynamicX = "0.5 * ${screen_width}";
        cloneData.dynamicY = "0.5 * ${screen_height}";
        ((ControlLayout) getParent()).addControlButton(cloneData);
    }

    /** Remove any trace of this button from the layout */
    public void removeButton() {
        getControlLayoutParent().getLayout().mControlDataList.remove(getProperties());
        getControlLayoutParent().removeView(this);
    }


    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()){
            case MotionEvent.ACTION_MOVE:
                //Send the event to be taken as a mouse action
                if(getProperties().passThruEnabled && CallbackBridge.isGrabbing()){
                    View gameSurface = getControlLayoutParent().getGameSurface();
                    if(gameSurface != null) gameSurface.dispatchTouchEvent(event);
                }

                //If out of bounds
                if(event.getX() < 0 || event.getX() > getControlView().getWidth() ||
                        event.getY() < 0 || event.getY() > getControlView().getHeight()){
                    if(getProperties().isSwipeable && !mIsPointerOutOfBounds){
                        //Remove keys
                        if(!triggerToggle()) {
                            sendKeyPresses(false);
                        }
                    }
                    mIsPointerOutOfBounds = true;
                    getControlLayoutParent().onTouch(this, event);
                    break;
                }

                //Else if we now are in bounds
                if(mIsPointerOutOfBounds) {
                    getControlLayoutParent().onTouch(this, event);
                    //RE-press the button
                    if(getProperties().isSwipeable && !getProperties().isToggle){
                        sendKeyPresses(true);
                    }
                }
                mIsPointerOutOfBounds = false;
                break;

            case MotionEvent.ACTION_DOWN: // 0
            case MotionEvent.ACTION_POINTER_DOWN: // 5
                if(!getProperties().isToggle){
                    sendKeyPresses(true);
                }
                break;

            case MotionEvent.ACTION_UP: // 1
            case MotionEvent.ACTION_CANCEL: // 3
            case MotionEvent.ACTION_POINTER_UP: // 6
                if(getProperties().passThruEnabled){
                    View gameSurface = getControlLayoutParent().getGameSurface();
                    if(gameSurface != null) gameSurface.dispatchTouchEvent(event);
                }
                if(mIsPointerOutOfBounds) getControlLayoutParent().onTouch(this, event);
                mIsPointerOutOfBounds = false;

                if(!triggerToggle()) {
                    sendKeyPresses(false);
                }
                break;

            default:
                return false;
        }

        return super.onTouchEvent(event);
    }



    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean triggerToggle(){
        //returns true a the toggle system is triggered
        if(mProperties.isToggle){
            mIsToggled = !mIsToggled;
            invalidate();
            sendKeyPresses(mIsToggled);
            return true;
        }
        return false;
    }

    public void sendKeyPresses(boolean isDown){
        if (mProperties == null) return;
        if (mProperties.isNormalButton) {
            if (mProperties.isAutoRepeat && !mProperties.isToggle) {
                if (isDown) {
                    startAutoRepeat();
                } else {
                    stopAutoRepeat();
                }
                return;
            }
            sendKeyPressesDirect(isDown);
            return;
        }
        if (mProperties.isDedicatedPvpSpecial()) {
            setActivated(isDown);
            handleDedicatedPvpAction(isDown);
            return;
        }
        if (mProperties.isAutoRepeat && !mProperties.isToggle) {
            if (mProperties.isSequenceMode()) {
                mAutoRepeatActive = isDown;
                handleSequencePress(isDown);
                return;
            }
            if (isDown) {
                startAutoRepeat();
            } else {
                stopAutoRepeat();
            }
            return;
        }
        sendKeyPressesDirect(isDown);
    }

    private void startAutoRepeat() {
        stopAutoRepeat();
        mAutoRepeatActive = true;
        setActivated(true);
        fireAutoRepeatPulse();
        int interval = (mProperties != null && mProperties.actionSpeedMs > 0)
                ? Math.max(40, mProperties.actionSpeedMs)
                : 90;
        mRepeatHandler.postDelayed(mRepeatRunnable, interval);
    }

    private void fireAutoRepeatPulse() {
        if (!mAutoRepeatActive) return;
        sendKeyPressesDirect(true);
        mRepeatHandler.postDelayed(() -> {
            if (mAutoRepeatActive) {
                sendKeyPressesDirect(false);
                setActivated(true);
            }
        }, 25);
    }

    private void stopAutoRepeat() {
        boolean wasActive = mAutoRepeatActive;
        mAutoRepeatActive = false;
        mRepeatHandler.removeCallbacksAndMessages(null);
        if (wasActive) {
            sendKeyPressesDirect(false);
        }
        setActivated(false);
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAutoRepeat();
        super.onDetachedFromWindow();
    }

    private void sendKeyPressesDirect(boolean isDown){
        setActivated(isDown);
        if (!mProperties.isToggle && mProperties.isSequenceMode()) {
            handleSequencePress(isDown);
            return;
        }
        for(int keycode : mProperties.keycodes){
            if(keycode >= GLFW_KEY_UNKNOWN){
                sendKeyPress(keycode, CallbackBridge.getCurrentMods(), isDown);
                com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.notifyKey(keycode, isDown);
                CallbackBridge.setModifiers(keycode, isDown);
            }else{
                sendSpecialKey(keycode, isDown);
            }
        }
    }


    private volatile boolean mPvpMacroRunning = false;
    private volatile boolean mSpearLungeHeld = false;

    private void tapKeyRaw(int keycode, int holdMs) throws InterruptedException {
        sendKeyPress(keycode, CallbackBridge.getCurrentMods(), true);
        com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.notifyKey(keycode, true);
        CallbackBridge.setModifiers(keycode, true);
        Thread.sleep(holdMs);
        sendKeyPress(keycode, CallbackBridge.getCurrentMods(), false);
        com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.notifyKey(keycode, false);
        CallbackBridge.setModifiers(keycode, false);
    }

    private void clickMouseRaw(int button, int holdMs) throws InterruptedException {
        sendMouseButton(button, true);
        Thread.sleep(holdMs);
        sendMouseButton(button, false);
    }

    private void handleDedicatedPvpAction(boolean isDown) {
        final int[] keys = mProperties.keycodes != null ? mProperties.keycodes.clone() : new int[0];
        for (int k : keys) {
            if (classifyAction(k) == SEQ_HELD) {
                sendKeyPress(k, CallbackBridge.getCurrentMods(), isDown);
                com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.notifyKey(k, isDown);
                CallbackBridge.setModifiers(k, isDown);
            }
        }

        boolean isSpearLunge = mProperties.containsKeycode(ControlData.SPECIALBTN_SPEARL_LUNGE);
        if (isSpearLunge) {
            if (!isDown) {
                mSpearLungeHeld = false;
                sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, false);
                return;
            }
            if (mSpearLungeHeld) return;
            mSpearLungeHeld = true;
            Thread t = new Thread(() -> {
                try {
                    java.util.List<Integer> slots = new java.util.ArrayList<>();
                    for (int k : keys) {
                        if (k >= LwjglGlfwKeycode.GLFW_KEY_1 && k <= LwjglGlfwKeycode.GLFW_KEY_9) {
                            slots.add(k);
                        }
                    }
                    // Attribute-swap Lunge: swap to fast-cooldown item -> LMB -> instant swap to Spear
                    int fastSlot = slots.size() >= 2 ? slots.get(0) : LwjglGlfwKeycode.GLFW_KEY_4;
                    int spearSlot = slots.size() >= 2 ? slots.get(1)
                            : (slots.size() == 1 ? slots.get(0) : LwjglGlfwKeycode.GLFW_KEY_2);

                    while (mSpearLungeHeld && isAttachedToWindow()) {
                        tapKeyRaw(fastSlot, 14);
                        Thread.sleep(16);
                        clickMouseRaw(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, 16);
                        Thread.sleep(10);
                        tapKeyRaw(spearSlot, 14);
                        if (!mSpearLungeHeld) break;
                        Thread.sleep(340);
                    }
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } finally {
                    sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, false);
                }
            }, "CloudLauncher-SpearLunge");
            t.setDaemon(true);
            t.start();
            return;
        }

        if (!isDown || mPvpMacroRunning) return;
        mPvpMacroRunning = true;

        final boolean isStunSlam = mProperties.containsKeycode(ControlData.SPECIALBTN_STUNSLAM);
        final boolean isPearlCatch = mProperties.containsKeycode(ControlData.SPECIALBTN_PEARL_CATCH);
        final boolean isAutoTotem = mProperties.containsKeycode(ControlData.SPECIALBTN_AUTO_TOTEM);
        final boolean isSwordMace = mProperties.containsKeycode(ControlData.SPECIALBTN_SWORD_MACE);

        Thread t = new Thread(() -> {
            try {
                java.util.List<Integer> hotbarSlots = new java.util.ArrayList<>();
                for (int k : keys) {
                    if (k >= LwjglGlfwKeycode.GLFW_KEY_1 && k <= LwjglGlfwKeycode.GLFW_KEY_9) {
                        hotbarSlots.add(k);
                    }
                }

                if (isStunSlam || isSwordMace) {
                    int slotA = hotbarSlots.size() >= 1 ? hotbarSlots.get(0) : LwjglGlfwKeycode.GLFW_KEY_1;
                    int slotB = hotbarSlots.size() >= 2 ? hotbarSlots.get(1) : LwjglGlfwKeycode.GLFW_KEY_3;
                    tapKeyRaw(slotA, 10);
                    Thread.sleep(10);
                    clickMouseRaw(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, 14);
                    Thread.sleep(28);
                    tapKeyRaw(slotB, 10);
                    Thread.sleep(10);
                    clickMouseRaw(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, 14);
                } else if (isPearlCatch) {
                    int pearlSlot = !hotbarSlots.isEmpty() ? hotbarSlots.get(0) : LwjglGlfwKeycode.GLFW_KEY_6;
                    int returnSlot = hotbarSlots.size() >= 2 ? hotbarSlots.get(1) : LwjglGlfwKeycode.GLFW_KEY_1;
                    tapKeyRaw(pearlSlot, 10);
                    Thread.sleep(14);
                    clickMouseRaw(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT, 36);
                    Thread.sleep(18);
                    tapKeyRaw(returnSlot, 10);
                } else if (isAutoTotem) {
                    int slot1 = !hotbarSlots.isEmpty() ? hotbarSlots.get(0) : LwjglGlfwKeycode.GLFW_KEY_9;
                    int slot2 = hotbarSlots.size() >= 2 ? hotbarSlots.get(1) : -1;
                    tapKeyRaw(LwjglGlfwKeycode.GLFW_KEY_E, 12);
                    Thread.sleep(50);
                    tapKeyRaw(slot1, 14);
                    Thread.sleep(24);
                    tapKeyRaw(LwjglGlfwKeycode.GLFW_KEY_F, 14);
                    if (slot2 != -1) {
                        Thread.sleep(24);
                        tapKeyRaw(slot2, 14);
                        Thread.sleep(24);
                        tapKeyRaw(slot1, 14);
                    }
                    Thread.sleep(20);
                    tapKeyRaw(LwjglGlfwKeycode.GLFW_KEY_E, 12);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } finally {
                mPvpMacroRunning = false;
            }
        }, "CloudLauncher-SpecialPvP");
        t.setDaemon(true);
        t.start();
    }

    private void sendSpecialKey(int keycode, boolean isDown){
        switch (keycode) {
            case ControlData.SPECIALBTN_KEYBOARD:
                if(isDown) MainActivity.switchKeyboardState();
                break;

            case ControlData.SPECIALBTN_TOGGLECTRL:
                if(isDown) getControlLayoutParent().toggleControlVisible();
                break;

            case ControlData.SPECIALBTN_VIRTUALMOUSE:
                if(isDown) MainActivity.toggleMouse(getContext());
                break;

            case ControlData.SPECIALBTN_MOUSEPRI:
                sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, isDown);
                break;

            case ControlData.SPECIALBTN_MOUSEMID:
                sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE, isDown);
                break;

            case ControlData.SPECIALBTN_MOUSESEC:
                sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT, isDown);
                break;

            case ControlData.SPECIALBTN_SCROLLDOWN:
                if (!isDown) CallbackBridge.sendScroll(0, 1d);
                break;

            case ControlData.SPECIALBTN_SCROLLUP:
                if (!isDown) CallbackBridge.sendScroll(0, -1d);
                break;
            case ControlData.SPECIALBTN_MENU:
                mControlLayout.notifyAppMenu();
                break;
        }
    }

    /* ---------------------------------------------------------------------------------
     * MACRO / SEQUENCE MODE
     * Used only when the button has 2+ attack actions or 2+ place actions.
     * Every attack/place fires as its own click (down, short hold, up) so the server counts each one.
     * --------------------------------------------------------------------------------- */
    private static final int SEQ_TICK_MS = 22;      // balanced ~1.5-tick Stun Slam (fast + reliable hit reg)
    private static final int SEQ_TAP_HOLD_MS = 14;  // 1-frame hotbar slot tap

    private static final int SEQ_SKIP = 0;
    private static final int SEQ_HELD = 1;
    private static final int SEQ_TAP_KEY = 2;
    private static final int SEQ_CLICK_PRI = 3;
    private static final int SEQ_CLICK_SEC = 4;
    private static final int SEQ_SPECIAL_TAP = 5;

    private final Object mSeqLock = new Object();
    private SequenceRun mSequenceRun;
    private boolean mIgnoreNextRelease = false;

    private static int classifyAction(int keycode) {
        if (keycode == GLFW_KEY_UNKNOWN) return SEQ_SKIP;
        if (keycode == ControlData.SPECIALBTN_MOUSEPRI) return SEQ_CLICK_PRI;
        if (keycode == ControlData.SPECIALBTN_MOUSESEC) return SEQ_CLICK_SEC;
        if (keycode < GLFW_KEY_UNKNOWN) return SEQ_SPECIAL_TAP;
        // Hotbar slots 1-9
        if (keycode >= LwjglGlfwKeycode.GLFW_KEY_1 && keycode <= LwjglGlfwKeycode.GLFW_KEY_9) return SEQ_TAP_KEY;
        // Everything else (Shift, Ctrl, W, Q...) behaves like before: held while the finger is down
        return SEQ_HELD;
    }

    private void handleSequencePress(boolean isDown) {
        synchronized (mSeqLock) {
            if (isDown) {
                if (mSequenceRun != null && !mSequenceRun.mFinished) {
                    // Previous macro still running: ignore this press (and its release)
                    mIgnoreNextRelease = true;
                    return;
                }
                mIgnoreNextRelease = false;
                SequenceRun run = new SequenceRun(mProperties.keycodes.clone(), mProperties.getActionSpeed());
                mSequenceRun = run;
                run.pressHeldKeys();
                Thread thread = new Thread(run, "CloudLauncher-ControlMacro");
                thread.setDaemon(true);
                thread.start();
            } else {
                if (mIgnoreNextRelease) {
                    mIgnoreNextRelease = false;
                    return;
                }
                if (mSequenceRun != null) mSequenceRun.fingerUp();
            }
        }
    }

    private class SequenceRun implements Runnable {
        private final int[] mKeys;
        private final int mSpeedMs;
        // guarded by mSeqLock
        boolean mFinished = false;
        private boolean mFingerUp = false;
        private boolean mHeldReleased = false;

        SequenceRun(int[] keys, int speedMs) {
            mKeys = keys;
            mSpeedMs = speedMs;
        }

        void pressHeldKeys() {
            for (int keycode : mKeys) {
                if (classifyAction(keycode) == SEQ_HELD) {
                    sendKeyPress(keycode, CallbackBridge.getCurrentMods(), true);
                    com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.notifyKey(keycode, true);
                    CallbackBridge.setModifiers(keycode, true);
                }
            }
        }

        private void releaseHeldKeys() {
            if (mHeldReleased) return;
            mHeldReleased = true;
            for (int keycode : mKeys) {
                if (classifyAction(keycode) == SEQ_HELD) {
                    sendKeyPress(keycode, CallbackBridge.getCurrentMods(), false);
                    com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.notifyKey(keycode, false);
                    CallbackBridge.setModifiers(keycode, false);
                }
            }
        }

        /** Called (with mSeqLock held) when the finger leaves the button */
        void fingerUp() {
            mFingerUp = true;
            if (mFinished) releaseHeldKeys();
        }

        @Override
        public void run() {
            try {
              do {
                int prevType = SEQ_SKIP;
                int prevHold = 0;
                for (int keycode : mKeys) {
                    int type = classifyAction(keycode);
                    if (type == SEQ_SKIP || type == SEQ_HELD) continue;

                    if (prevType != SEQ_SKIP) {
                        boolean sameClickType = type == prevType && (type == SEQ_CLICK_PRI || type == SEQ_CLICK_SEC);
                        // Apply fast speed across all sequence steps (e.g. Axe -> LMB -> Mace -> LMB Stun Slam)
                        long stepTarget = sameClickType ? Math.max(35, mSpeedMs) : Math.min(SEQ_TICK_MS, mSpeedMs);
                        long gap = Math.max(2, stepTarget - prevHold);
                        if (gap > 0) Thread.sleep(gap);
                    }

                    switch (type) {
                        case SEQ_CLICK_PRI:
                        case SEQ_CLICK_SEC: {
                            int button = type == SEQ_CLICK_PRI ? LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT : LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT;
                            int hold = Math.max(16, Math.min(22, mSpeedMs / 2));
                            sendMouseButton(button, true);
                            Thread.sleep(hold);
                            sendMouseButton(button, false);
                            prevHold = hold;
                            break;
                        }
                        case SEQ_TAP_KEY: {
                            int tapHold = Math.max(3, Math.min(SEQ_TAP_HOLD_MS, mSpeedMs / 2));
                            sendKeyPress(keycode, CallbackBridge.getCurrentMods(), true);
                            com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.notifyKey(keycode, true);
                            CallbackBridge.setModifiers(keycode, true);
                            Thread.sleep(tapHold);
                            sendKeyPress(keycode, CallbackBridge.getCurrentMods(), false);
                            com.movtery.zalithlauncher.feature.keyboard.OnScreenKeyboardOverlay.notifyKey(keycode, false);
                            CallbackBridge.setModifiers(keycode, false);
                            prevHold = tapHold;
                            break;
                        }
                        case SEQ_SPECIAL_TAP: {
                            final int special = keycode;
                            // Some specials touch views, so they must run on the UI thread
                            ControlButton.this.post(() -> {
                                sendSpecialKey(special, true);
                                sendSpecialKey(special, false);
                            });
                            prevHold = 0;
                            break;
                        }
                    }
                    prevType = type;
                }
                if (mProperties.isAutoRepeat && mAutoRepeatActive && !mFingerUp) {
                    int repeatGap = Math.max(25, mSpeedMs);
                    Thread.sleep(repeatGap);
                }
              } while (mProperties.isAutoRepeat && mAutoRepeatActive && !mFingerUp && isAttachedToWindow());
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } finally {
                synchronized (mSeqLock) {
                    mFinished = true;
                    if (mFingerUp) releaseHeldKeys();
                }
            }
        }
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }
}
