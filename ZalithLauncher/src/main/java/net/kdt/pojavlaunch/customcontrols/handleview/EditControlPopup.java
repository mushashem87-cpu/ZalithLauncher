package net.kdt.pojavlaunch.customcontrols.handleview;


import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static net.kdt.pojavlaunch.Tools.currentDisplayMetrics;

import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.Interpolator;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import androidx.constraintlayout.widget.ConstraintLayout;

import com.kdt.DefocusableScrollView;
import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.feature.log.Logging;
import com.movtery.zalithlauncher.listener.SimpleTextWatcher;
import com.movtery.zalithlauncher.ui.dialog.KeyboardDialog;

import net.kdt.pojavlaunch.EfficientAndroidLWJGLKeycode;
import net.kdt.pojavlaunch.colorselector.ColorSelector;
import net.kdt.pojavlaunch.customcontrols.ControlData;
import net.kdt.pojavlaunch.customcontrols.ControlDrawerData;
import net.kdt.pojavlaunch.customcontrols.ControlJoystickData;
import net.kdt.pojavlaunch.customcontrols.buttons.ControlDrawer;
import net.kdt.pojavlaunch.customcontrols.buttons.ControlInterface;

import java.util.List;

/**
 * Class providing a sort of popup on top of a Layout, allowing to edit a given ControlButton
 */
public class EditControlPopup {
    private final Context context;
    protected final Spinner[] mKeycodeSpinners = new Spinner[ControlData.KEYCODE_SLOTS];
    private KeyboardDialog keyboardDialog;
    private final DefocusableScrollView mScrollView;
    private final ColorSelector mColorSelector;

    private final ObjectAnimator mEditPopupAnimator;
    private final ObjectAnimator mColorEditorAnimator;
    private final int mMargin;
    public boolean internalChanges = false; // True when we programmatically change stuff.
    private final View.OnLayoutChangeListener mLayoutChangedListener = new View.OnLayoutChangeListener() {
        @Override
        public void onLayoutChange(View v, int left, int top, int right, int bottom, int oldLeft, int oldTop, int oldRight, int oldBottom) {
            if (internalChanges) return;

            internalChanges = true;
            int width = (int) (safeParseFloat(mWidthEditText.getText().toString()));

            if (width >= 0 && Math.abs(right - width) > 1) {
                mWidthEditText.setText(String.valueOf(right - left));
            }
            int height = (int) (safeParseFloat(mHeightEditText.getText().toString()));
            if (height >= 0 && Math.abs(bottom - height) > 1) {
                mHeightEditText.setText(String.valueOf(bottom - top));
            }

            internalChanges = false;
        }
    };
    protected EditText mNameEditText, mWidthEditText, mHeightEditText;
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    protected Switch mToggleSwitch, mPassthroughSwitch, mSwipeableSwitch, mAutoRepeatSwitch, mNormalButtonSwitch, mForwardLockSwitch, mAbsoluteTrackingSwitch;
    protected Spinner mOrientationSpinner;
    protected TextView[] mKeycodeTextviews = new TextView[ControlData.KEYCODE_SLOTS];
    private final View[] mMappingPlusViews = new View[3];
    private TextView mActionSpeedTextView;
    private TextView mMoreActionsButton;
    private android.widget.LinearLayout mExtraActionsContainer;
    private EditText mActionSpeedEditText;
    protected SeekBar mStrokeWidthSeekbar, mCornerRadiusSeekbar, mAlphaSeekbar;
    protected TextView mStrokePercentTextView, mCornerRadiusPercentTextView, mAlphaPercentTextView;
    protected TextView mSelectBackgroundColor, mSelectStrokeColor;
    protected ArrayAdapter<String> mAdapter;
    protected List<String> mSpecialArray;
    protected CheckBox mDisplayInGameCheckbox, mDisplayInMenuCheckbox;
    private ConstraintLayout mRootView;
    private boolean mDisplaying = false;
    private boolean mDisplayingColor = false;
    private ControlInterface mCurrentlyEditedButton;
    // Decorative textviews
    private TextView mOrientationTextView, mMappingTextView, mNameTextView,
            mCornerRadiusTextView, mVisibilityTextView, mSizeTextview, mSizeXTextView;


    public EditControlPopup(Context context, ViewGroup parent) {
        this.context = context;

        mScrollView = (DefocusableScrollView) LayoutInflater.from(context).inflate(R.layout.dialog_control_button_setting, parent, false);
        parent.addView(mScrollView);

        mMargin = context.getResources().getDimensionPixelOffset(R.dimen._20sdp);

        mColorSelector = new ColorSelector(context, parent, null);
        mColorSelector.getRootView().setElevation(11);
        mColorSelector.getRootView().setTranslationZ(11);
        mColorSelector.getRootView().setX(-context.getResources().getDimensionPixelOffset(R.dimen._280sdp));

        mEditPopupAnimator = ObjectAnimator.ofFloat(mScrollView, "x", 0).setDuration(600);
        mColorEditorAnimator = ObjectAnimator.ofFloat(mColorSelector.getRootView(), "x", 0).setDuration(600);
        Interpolator decelerate = new AccelerateDecelerateInterpolator();
        mEditPopupAnimator.setInterpolator(decelerate);
        mColorEditorAnimator.setInterpolator(decelerate);

        mScrollView.setElevation(10);
        mScrollView.setTranslationZ(10);
        mScrollView.setX(-context.getResources().getDimensionPixelOffset(R.dimen._280sdp));

        bindLayout();
        loadAdapter();

        setupRealTimeListeners();
    }

    public static void setPercentageText(TextView textView, int progress) {
        textView.setText(textView.getContext().getString(R.string.percent_format, progress));
    }

    /**
     * Slide the layout into the visible screen area
     */
    public void appear(boolean fromRight) {
        disappearColor(); // When someone jumps from a button to another

        if (fromRight) {
            if (!mDisplaying || !isAtRight()) {
                mEditPopupAnimator.setFloatValues(currentDisplayMetrics.widthPixels, currentDisplayMetrics.widthPixels - mScrollView.getWidth() - mMargin);
                mEditPopupAnimator.start();
            }
        } else {
            if (!mDisplaying || isAtRight()) {
                mEditPopupAnimator.setFloatValues(-mScrollView.getWidth(), mMargin);
                mEditPopupAnimator.start();
            }
        }

        mDisplaying = true;
    }

    /**
     * Slide out the layout
     */
    public void disappear() {
        if (!mDisplaying) return;

        mDisplaying = false;
        if (isAtRight())
            mEditPopupAnimator.setFloatValues(currentDisplayMetrics.widthPixels - mScrollView.getWidth() - mMargin, currentDisplayMetrics.widthPixels);
        else
            mEditPopupAnimator.setFloatValues(mMargin, -mScrollView.getWidth());

        mEditPopupAnimator.start();
    }

    /**
     * Slide the layout into the visible screen area
     */
    public void appearColor(boolean fromRight, int color) {
        if (fromRight) {
            if (!mDisplayingColor || !isAtRight()) {
                mColorEditorAnimator.setFloatValues(currentDisplayMetrics.widthPixels, currentDisplayMetrics.widthPixels - mScrollView.getWidth() - mMargin);
                mColorEditorAnimator.start();
            }
        } else {
            if (!mDisplayingColor || isAtRight()) {
                mColorEditorAnimator.setFloatValues(-mScrollView.getWidth(), mMargin);
                mColorEditorAnimator.start();
            }
        }

        // Adjust the color selector to have the same size as the control settings
        ViewGroup.LayoutParams params = mColorSelector.getRootView().getLayoutParams();
        params.height = mScrollView.getHeight();
        mColorSelector.getRootView().setLayoutParams(params);

        mDisplayingColor = true;
        mColorSelector.show(color == -1 ? Color.WHITE : color);
    }

    /**
     * Slide out the layout
     */
    public void disappearColor() {
        if (!mDisplayingColor) return;

        mDisplayingColor = false;
        if (isAtRight())
            mColorEditorAnimator.setFloatValues(currentDisplayMetrics.widthPixels - mScrollView.getWidth() - mMargin, currentDisplayMetrics.widthPixels);
        else
            mColorEditorAnimator.setFloatValues(mMargin, -mScrollView.getWidth());

        mColorEditorAnimator.start();
    }

    /**
     * Slide out the first visible layer.
     *
     * @return True if the last layer is disappearing
     */
    public boolean disappearLayer() {
        if (mDisplayingColor) {
            disappearColor();
            return false;
        } else {
            disappear();
            return true;
        }
    }

    /**
     * Switch the panels position if needed
     */
    public void adaptPanelPosition() {
        if (mDisplaying) {
            boolean isAtRight = mCurrentlyEditedButton.getControlView().getX() + mCurrentlyEditedButton.getControlView().getWidth() / 2f < currentDisplayMetrics.widthPixels / 2f;
            appear(isAtRight);
        }
    }

    public void destroy() {
        ((ViewGroup) mScrollView.getParent()).removeView(mColorSelector.getRootView());
        ((ViewGroup) mScrollView.getParent()).removeView(mScrollView);
    }

    private void loadAdapter() {
        //Initialize adapter for keycodes
        mAdapter = new ArrayAdapter<>(context, R.layout.item_centered_textview);
        mSpecialArray = ControlData.buildSpecialButtonArray(context);

        mAdapter.addAll(mSpecialArray);
        mAdapter.addAll(EfficientAndroidLWJGLKeycode.generateKeyName());
        mAdapter.setDropDownViewResource(android.R.layout.simple_list_item_single_choice);

        for (Spinner spinner : mKeycodeSpinners) {
            spinner.setAdapter(mAdapter);
        }

        // Orientation spinner
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item);
        adapter.addAll(ControlDrawerData.getOrientations(context));
        adapter.setDropDownViewResource(android.R.layout.simple_list_item_single_choice);

        mOrientationSpinner.setAdapter(adapter);
    }

    private void setDefaultVisibilitySetting() {
        for (int i = 0; i < mRootView.getChildCount(); ++i) {
            mRootView.getChildAt(i).setVisibility(VISIBLE);
        }
        for(Spinner s : mKeycodeSpinners) {
            s.setVisibility(View.INVISIBLE);
        }
    }

    private boolean isAtRight() {
        return mScrollView.getX() > currentDisplayMetrics.widthPixels / 2f;
    }

    /* LOADING VALUES */

    /**
     * Load values for basic control data
     */
    public void loadValues(ControlData data) {
        data.ensureKeycodeSlots();
        setDefaultVisibilitySetting();
        mOrientationTextView.setVisibility(GONE);
        mOrientationSpinner.setVisibility(GONE);
        mForwardLockSwitch.setVisibility(GONE);
        mAbsoluteTrackingSwitch.setVisibility(GONE);

        mNameEditText.setText(data.name);
        mWidthEditText.setText(String.valueOf(data.getWidth()));
        mHeightEditText.setText(String.valueOf(data.getHeight()));

        mAlphaSeekbar.setProgress((int) (data.opacity * 100));
        mStrokeWidthSeekbar.setProgress((int) data.strokeWidth * 10);
        mCornerRadiusSeekbar.setProgress((int) data.cornerRadius);

        setPercentageText(mAlphaPercentTextView, (int) (data.opacity * 100));
        setPercentageText(mStrokePercentTextView, (int) data.strokeWidth * 10);
        setPercentageText(mCornerRadiusPercentTextView, (int) data.cornerRadius);

        mToggleSwitch.setChecked(data.isToggle);
        mPassthroughSwitch.setChecked(data.passThruEnabled);
        mSwipeableSwitch.setChecked(data.isSwipeable);
        mAutoRepeatSwitch.setChecked(data.isAutoRepeat);
        mNormalButtonSwitch.setChecked(data.isNormalButton);

        mDisplayInGameCheckbox.setChecked(data.displayInGame);
        mDisplayInMenuCheckbox.setChecked(data.displayInMenu);

        mActionSpeedEditText.setText(data.actionSpeedMs > 0 ? String.valueOf(data.actionSpeedMs) : "");

        updateMoreActionsText(data.keycodes.length);
        for (int i = 0; i < Math.min(data.keycodes.length, mKeycodeSpinners.length); i++) {
            if (data.keycodes[i] < 0) {
                mKeycodeSpinners[i].setSelection(data.keycodes[i] + mSpecialArray.size());
            } else {
                mKeycodeSpinners[i].setSelection(EfficientAndroidLWJGLKeycode.getIndexByValue(data.keycodes[i]) + mSpecialArray.size());
            }
        }
    }

    private void hideMacroViews() {
        for (View plus : mMappingPlusViews) plus.setVisibility(GONE);
        mActionSpeedTextView.setVisibility(GONE);
        mActionSpeedEditText.setVisibility(GONE);
        mMoreActionsButton.setVisibility(GONE);
        if (mExtraActionsContainer != null) mExtraActionsContainer.setVisibility(GONE);
    }

    /**
     * Load values for extended control data
     */
    public void loadValues(ControlDrawerData data) {
        loadValues(data.properties);

        mOrientationSpinner.setSelection(
                ControlDrawerData.orientationToInt(data.orientation));

        mMappingTextView.setVisibility(GONE);
        for (int i = 0; i < mKeycodeSpinners.length; i++) {
            mKeycodeSpinners[i].setVisibility(GONE);
            mKeycodeTextviews[i].setVisibility(GONE);
        }
        hideMacroViews();

        mOrientationTextView.setVisibility(VISIBLE);
        mOrientationSpinner.setVisibility(VISIBLE);

        mSwipeableSwitch.setVisibility(View.GONE);
        mAutoRepeatSwitch.setVisibility(View.GONE);
        mNormalButtonSwitch.setVisibility(View.GONE);
        mPassthroughSwitch.setVisibility(View.GONE);
        mToggleSwitch.setVisibility(View.GONE);
    }

    /**
     * Load values for the joystick
     */
    public void loadJoystickValues(ControlJoystickData data) {
        loadValues(data);

        mMappingTextView.setVisibility(GONE);
        for (int i = 0; i < mKeycodeSpinners.length; i++) {
            mKeycodeSpinners[i].setVisibility(GONE);
            mKeycodeTextviews[i].setVisibility(GONE);
        }
        hideMacroViews();

        mNameTextView.setVisibility(GONE);
        mNameEditText.setVisibility(GONE);

        mCornerRadiusTextView.setVisibility(GONE);
        mCornerRadiusSeekbar.setVisibility(GONE);
        mCornerRadiusPercentTextView.setVisibility(GONE);

        mSwipeableSwitch.setVisibility(View.GONE);
        mAutoRepeatSwitch.setVisibility(View.GONE);
        mNormalButtonSwitch.setVisibility(View.GONE);
        mPassthroughSwitch.setVisibility(View.GONE);
        mToggleSwitch.setVisibility(View.GONE);

        mForwardLockSwitch.setVisibility(VISIBLE);
        mForwardLockSwitch.setChecked(data.forwardLock);

        mAbsoluteTrackingSwitch.setVisibility(VISIBLE);
        mAbsoluteTrackingSwitch.setChecked(data.absolute);
    }

    /**
     * Load values for sub buttons
     */
    public void loadSubButtonValues(ControlData data, ControlDrawerData.Orientation drawerOrientation) {
        loadValues(data);

        // Size linked to the parent drawer depending on the drawer settings
        if(drawerOrientation != ControlDrawerData.Orientation.FREE){
            mSizeTextview.setVisibility(GONE);
            mSizeXTextView.setVisibility(GONE);
            mWidthEditText.setVisibility(GONE);
            mHeightEditText.setVisibility(GONE);
        }

        // No conditional, already depends on the parent drawer visibility
        mVisibilityTextView.setVisibility(GONE);
        mDisplayInMenuCheckbox.setVisibility(GONE);
        mDisplayInGameCheckbox.setVisibility(GONE);
    }


    private void bindLayout() {
        mRootView = mScrollView.findViewById(R.id.edit_layout);
        mNameEditText = mScrollView.findViewById(R.id.editName_editText);
        mWidthEditText = mScrollView.findViewById(R.id.editSize_editTextX);
        mHeightEditText = mScrollView.findViewById(R.id.editSize_editTextY);
        mToggleSwitch = mScrollView.findViewById(R.id.checkboxToggle);
        mPassthroughSwitch = mScrollView.findViewById(R.id.checkboxPassThrough);
        mSwipeableSwitch = mScrollView.findViewById(R.id.checkboxSwipeable);
        mAutoRepeatSwitch = mScrollView.findViewById(R.id.checkboxAutoRepeat);
        mNormalButtonSwitch = mScrollView.findViewById(R.id.checkboxNormalButton);
        mForwardLockSwitch = mScrollView.findViewById(R.id.checkboxForwardLock);
        mAbsoluteTrackingSwitch = mScrollView.findViewById(R.id.checkboxAbsoluteFingerTracking);
        mKeycodeSpinners[0] = mScrollView.findViewById(R.id.editMapping_spinner_1);
        mKeycodeSpinners[1] = mScrollView.findViewById(R.id.editMapping_spinner_2);
        mKeycodeSpinners[2] = mScrollView.findViewById(R.id.editMapping_spinner_3);
        mKeycodeSpinners[3] = mScrollView.findViewById(R.id.editMapping_spinner_4);
        mKeycodeSpinners[4] = mScrollView.findViewById(R.id.editMapping_spinner_5);
        mKeycodeSpinners[5] = mScrollView.findViewById(R.id.editMapping_spinner_6);
        mKeycodeTextviews[0] = mScrollView.findViewById(R.id.mapping_1_textview);
        mKeycodeTextviews[1] = mScrollView.findViewById(R.id.mapping_2_textview);
        mKeycodeTextviews[2] = mScrollView.findViewById(R.id.mapping_3_textview);
        mKeycodeTextviews[3] = mScrollView.findViewById(R.id.mapping_4_textview);
        mKeycodeTextviews[4] = mScrollView.findViewById(R.id.mapping_5_textview);
        mKeycodeTextviews[5] = mScrollView.findViewById(R.id.mapping_6_textview);
        mMappingPlusViews[0] = mScrollView.findViewById(R.id.editMapping_plus_1);
        mMappingPlusViews[1] = mScrollView.findViewById(R.id.editMapping_plus_3);
        mMappingPlusViews[2] = mScrollView.findViewById(R.id.editMapping_plus_5);
        mActionSpeedTextView = mScrollView.findViewById(R.id.editActionSpeed_textView);
        mActionSpeedEditText = mScrollView.findViewById(R.id.editActionSpeed_editText);
        mExtraActionsContainer = mScrollView.findViewById(R.id.editExtraActions_container);
        mMoreActionsButton = mScrollView.findViewById(R.id.editMoreActions_button);
        mMoreActionsButton.setOnClickListener(v -> addInlineExtraAction());
        com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.applyThemeRecursive(mScrollView, context);
        mOrientationSpinner = mScrollView.findViewById(R.id.editOrientation_spinner);
        mStrokeWidthSeekbar = mScrollView.findViewById(R.id.editStrokeWidth_seekbar);
        mCornerRadiusSeekbar = mScrollView.findViewById(R.id.editCornerRadius_seekbar);
        mAlphaSeekbar = mScrollView.findViewById(R.id.editButtonOpacity_seekbar);
        mSelectBackgroundColor = mScrollView.findViewById(R.id.editBackgroundColor_textView);
        mSelectStrokeColor = mScrollView.findViewById(R.id.editStrokeColor_textView);
        mStrokePercentTextView = mScrollView.findViewById(R.id.editStrokeWidth_textView_percent);
        mAlphaPercentTextView = mScrollView.findViewById(R.id.editButtonOpacity_textView_percent);
        mCornerRadiusPercentTextView = mScrollView.findViewById(R.id.editCornerRadius_textView_percent);
        mDisplayInGameCheckbox = mScrollView.findViewById(R.id.visibility_game_checkbox);
        mDisplayInMenuCheckbox = mScrollView.findViewById(R.id.visibility_menu_checkbox);

        //Decorative stuff
        mMappingTextView = mScrollView.findViewById(R.id.editMapping_textView);
        mOrientationTextView = mScrollView.findViewById(R.id.editOrientation_textView);
        mNameTextView = mScrollView.findViewById(R.id.editName_textView);
        mCornerRadiusTextView = mScrollView.findViewById(R.id.editCornerRadius_textView);
        mVisibilityTextView = mScrollView.findViewById(R.id.visibility_textview);
        mSizeTextview = mScrollView.findViewById(R.id.editSize_textView);
        mSizeXTextView = mScrollView.findViewById(R.id.editSize_x_textView);

        keyboardDialog = new KeyboardDialog(this.context);
    }

    /**
     * A long function linking all the displayed data on the popup and,
     * the currently edited mCurrentlyEditedButton
     * @noinspection SuspiciousNameCombination
     */
    public void setupRealTimeListeners() {
        mNameEditText.addTextChangedListener((SimpleTextWatcher) s -> {
            if (internalChanges) return;

            mCurrentlyEditedButton.getProperties().name = s.toString();

            // Cheap and unoptimized, doesn't break the abstraction layer
            mCurrentlyEditedButton.setProperties(mCurrentlyEditedButton.getProperties(), false);
        });

        mWidthEditText.addTextChangedListener((SimpleTextWatcher) s -> {
            if (internalChanges) return;

            float width = safeParseFloat(s.toString());
            if (width >= 0) {
                mCurrentlyEditedButton.getProperties().setWidth(width);
                if (mCurrentlyEditedButton.getProperties() instanceof ControlJoystickData) {
                    // Joysticks are square
                    mCurrentlyEditedButton.getProperties().setHeight(width);
                }
                mCurrentlyEditedButton.updateProperties();
            }
        });

        mHeightEditText.addTextChangedListener((SimpleTextWatcher) s -> {
            if (internalChanges) return;

            float height = safeParseFloat(s.toString());
            if (height >= 0) {
                mCurrentlyEditedButton.getProperties().setHeight(height);
                if (mCurrentlyEditedButton.getProperties() instanceof ControlJoystickData) {
                    // Joysticks are square
                    mCurrentlyEditedButton.getProperties().setWidth(height);
                }
                mCurrentlyEditedButton.updateProperties();
            }
        });

        mActionSpeedEditText.addTextChangedListener((SimpleTextWatcher) s -> {
            if (internalChanges) return;
            int speed = 0; // 0 = default
            try {
                speed = Integer.parseInt(s.toString().trim());
            } catch (NumberFormatException ignored) {
            }
            mCurrentlyEditedButton.getProperties().actionSpeedMs =
                    speed <= 0 ? 0 : Math.max(ControlData.MIN_ACTION_SPEED_MS, Math.min(ControlData.MAX_ACTION_SPEED_MS, speed));
        });

        mSwipeableSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            mCurrentlyEditedButton.getProperties().isSwipeable = isChecked;
        });
        mAutoRepeatSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            mCurrentlyEditedButton.getProperties().isAutoRepeat = isChecked;
        });
        mNormalButtonSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            mCurrentlyEditedButton.getProperties().isNormalButton = isChecked;
        });
        mToggleSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            mCurrentlyEditedButton.getProperties().isToggle = isChecked;
        });
        mPassthroughSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            mCurrentlyEditedButton.getProperties().passThruEnabled = isChecked;
        });
        mForwardLockSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            if(mCurrentlyEditedButton.getProperties() instanceof ControlJoystickData){
                ((ControlJoystickData) mCurrentlyEditedButton.getProperties()).forwardLock = isChecked;
            }
        });
        mAbsoluteTrackingSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            if(mCurrentlyEditedButton.getProperties() instanceof ControlJoystickData){
                ((ControlJoystickData) mCurrentlyEditedButton.getProperties()).absolute = isChecked;
            }
        });

        mAlphaSeekbar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (internalChanges) return;
                mCurrentlyEditedButton.getProperties().opacity = mAlphaSeekbar.getProgress() / 100f;
                mCurrentlyEditedButton.getControlView().setAlpha(mAlphaSeekbar.getProgress() / 100f);
                setPercentageText(mAlphaPercentTextView, progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        mStrokeWidthSeekbar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (internalChanges) return;
                mCurrentlyEditedButton.getProperties().strokeWidth = mStrokeWidthSeekbar.getProgress() / 10F;
                mCurrentlyEditedButton.setBackground();
                setPercentageText(mStrokePercentTextView, progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        mCornerRadiusSeekbar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (internalChanges) return;
                mCurrentlyEditedButton.getProperties().cornerRadius = mCornerRadiusSeekbar.getProgress();
                mCurrentlyEditedButton.setBackground();
                setPercentageText(mCornerRadiusPercentTextView, progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });


        for (int i = 0; i < mKeycodeSpinners.length; ++i) {
            int finalI = i;
            mKeycodeTextviews[i].setOnClickListener(v -> keyboardDialog.setOnKeycodeSelectListener(index -> {
                mKeycodeSpinners[finalI].setSelection(index);
                updateKeycodeText(index, finalI);
            }).show());

            mKeycodeSpinners[i].setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    updateKeycodeText(position, finalI);
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            });
        }


        mOrientationSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                // Side note, spinner listeners are fired later than all the other ones.
                // Meaning the internalChanges bool is useless here.

                if (mCurrentlyEditedButton instanceof ControlDrawer) {
                    ((ControlDrawer) mCurrentlyEditedButton).drawerData.orientation = ControlDrawerData.intToOrientation(mOrientationSpinner.getSelectedItemPosition());
                    ((ControlDrawer) mCurrentlyEditedButton).syncButtons();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        mDisplayInGameCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            mCurrentlyEditedButton.getProperties().displayInGame = isChecked;
        });

        mDisplayInMenuCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (internalChanges) return;
            mCurrentlyEditedButton.getProperties().displayInMenu = isChecked;
        });

        mSelectStrokeColor.setOnClickListener(v -> {
            mColorSelector.setAlphaEnabled(false);
            mColorSelector.setColorSelectionListener(color -> {
                mCurrentlyEditedButton.getProperties().strokeColor = color;
                mCurrentlyEditedButton.setBackground();
            });
            appearColor(isAtRight(), mCurrentlyEditedButton.getProperties().strokeColor);
        });

        mSelectBackgroundColor.setOnClickListener(v -> {
            mColorSelector.setAlphaEnabled(true);
            mColorSelector.setColorSelectionListener(color -> {
                mCurrentlyEditedButton.getProperties().bgColor = color;
                mCurrentlyEditedButton.setBackground();
            });
            appearColor(isAtRight(), mCurrentlyEditedButton.getProperties().bgColor);
        });
    }


    /* UNLIMITED ACTIONS: actions 7+ live in this list dialog (the first 6 stay in the panel) */


    private void buildSpecialSlotPicker(ControlData props) {
        mExtraActionsContainer.setVisibility(VISIBLE);
        float d = context.getResources().getDisplayMetrics().density;
        int accent = com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(context);

        android.widget.LinearLayout card = new android.widget.LinearLayout(context);
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        card.setPadding((int) (8 * d), (int) (8 * d), (int) (8 * d), (int) (8 * d));
        card.setBackground(com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(context, accent, 10, true));
        android.widget.LinearLayout.LayoutParams clp = new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = (int) (6 * d);
        card.setLayoutParams(clp);

        String label1 = "Slot 1 (1-9)";
        String label2 = "Slot 2 (1-9)";
        if (props.containsKeycode(ControlData.SPECIALBTN_AUTO_TOTEM)) {
            label1 = "Main Totem Slot (default 9)";
            label2 = "2nd Totem -> Back to Slot 1 (optional)";
        } else if (props.containsKeycode(ControlData.SPECIALBTN_STUNSLAM)) {
            label1 = "Axe Slot (default 1)";
            label2 = "Mace Slot (default 3)";
        } else if (props.containsKeycode(ControlData.SPECIALBTN_SWORD_MACE)) {
            label1 = "Sword Slot (default 1)";
            label2 = "Mace Slot (default 3)";
        } else if (props.containsKeycode(ControlData.SPECIALBTN_SPEARL_LUNGE)) {
            label1 = "Low-CD Item Slot (default 4)";
            label2 = "Spear Slot (default 2)";
        } else if (props.containsKeycode(ControlData.SPECIALBTN_PEARL_CATCH)) {
            label1 = "Pearl Slot (default 6)";
            label2 = "Return Slot (default 1)";
        }

        int cur1 = getHotbarSlotAt(props, 0);
        int cur2 = getHotbarSlotAt(props, 1);

        card.addView(buildSlotRow(props, label1, 0, cur1, accent, d));
        card.addView(buildSlotRow(props, label2, 1, cur2, accent, d));
        mExtraActionsContainer.addView(card);
    }

    private int getHotbarSlotAt(ControlData props, int which) {
        if (props.keycodes == null) return 0;
        int found = 0;
        for (int k : props.keycodes) {
            if (k >= net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_1
                    && k <= net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_9) {
                if (found == which) return (k - net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_1) + 1;
                found++;
            }
        }
        return 0;
    }

    private void setHotbarSlotAt(ControlData props, int which, int slotNumber) {
        props.ensureKeycodeSlots();
        int specialKey = 0;
        int slot1 = 0;
        int slot2 = 0;
        int found = 0;
        for (int k : props.keycodes) {
            if (k < 0 && specialKey == 0) specialKey = k;
            else if (k >= net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_1
                    && k <= net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_9) {
                if (found == 0) slot1 = k;
                else if (found == 1) slot2 = k;
                found++;
            }
        }
        int newKey = (slotNumber >= 1 && slotNumber <= 9)
                ? (net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_1 + slotNumber - 1)
                : 0;
        if (which == 0) slot1 = newKey;
        else slot2 = newKey;

        props.keycodes[0] = specialKey;
        props.keycodes[1] = slot1;
        props.keycodes[2] = slot2;
        for (int i = 0; i < Math.min(3, mKeycodeSpinners.length); i++) {
            mKeycodeSpinners[i].setSelection(positionForKeycode(props.keycodes[i]));
        }
        rebuildInlineExtraActions();
    }

    private View buildSlotRow(ControlData props, String title, int which, int activeSlot, int accent, float d) {
        android.widget.LinearLayout wrap = new android.widget.LinearLayout(context);
        wrap.setOrientation(android.widget.LinearLayout.VERTICAL);
        wrap.setPadding(0, (int) (3 * d), 0, (int) (4 * d));

        TextView tv = new TextView(context);
        tv.setText(title);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(11);
        wrap.addView(tv);

        android.widget.LinearLayout pills = new android.widget.LinearLayout(context);
        pills.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        pills.setPadding(0, (int) (3 * d), 0, 0);

        for (int n = 1; n <= 9; n++) {
            final int num = n;
            TextView p = new TextView(context);
            p.setText(String.valueOf(num));
            p.setTextColor(Color.WHITE);
            p.setTextSize(11);
            p.setGravity(android.view.Gravity.CENTER);
            boolean sel = (num == activeSlot);
            p.setBackground(sel
                    ? com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.accentButton(context, accent, 6)
                    : com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.glassCard(context, accent, 6, false));
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    0, (int) (24 * d), 1f);
            lp.setMargins((int) (1.5f * d), 0, (int) (1.5f * d), 0);
            p.setOnClickListener(v -> setHotbarSlotAt(props, which, sel ? 0 : num));
            pills.addView(p, lp);
        }
        wrap.addView(pills);
        return wrap;
    }

    private void updateMoreActionsText(int total) {
        int extra = Math.max(0, total - ControlData.KEYCODE_SLOTS);
        mMoreActionsButton.setText(extra == 0 ? "+ Add Key Action" : "+ Add Key Action (" + total + " total)");
        rebuildInlineExtraActions();
    }

    private int positionForKeycode(int keycode) {
        if (keycode < 0) return keycode + mSpecialArray.size();
        return EfficientAndroidLWJGLKeycode.getIndexByValue(keycode) + mSpecialArray.size();
    }

    private int keycodeForPosition(int position) {
        if (position < mSpecialArray.size()) return position - mSpecialArray.size();
        return EfficientAndroidLWJGLKeycode.getValueByIndex(position - mSpecialArray.size());
    }

    private void addInlineExtraAction() {
        if (mCurrentlyEditedButton == null) return;
        ControlData props = mCurrentlyEditedButton.getProperties();
        props.ensureKeycodeSlots();
        if (props.keycodes.length >= ControlData.MAX_KEYCODES) return;
        int[] arr = new int[props.keycodes.length + 1];
        System.arraycopy(props.keycodes, 0, arr, 0, props.keycodes.length);
        arr[props.keycodes.length] = 0;
        props.keycodes = arr;
        updateMoreActionsText(arr.length);
    }

    private void rebuildInlineExtraActions() {
        if (mExtraActionsContainer == null) return;
        mExtraActionsContainer.removeAllViews();
        if (mCurrentlyEditedButton == null) return;
        ControlData props = mCurrentlyEditedButton.getProperties();
        if (props.isDedicatedPvpSpecial()) {
            buildSpecialSlotPicker(props);
        }
        if (props.keycodes == null || props.keycodes.length <= ControlData.KEYCODE_SLOTS) {
            mExtraActionsContainer.setVisibility(props.isDedicatedPvpSpecial() ? VISIBLE : GONE);
            return;
        }
        mExtraActionsContainer.setVisibility(VISIBLE);
        float d = context.getResources().getDisplayMetrics().density;
        int accent = com.movtery.zalithlauncher.feature.theme.ThemeManager.accent(context);
        for (int i = ControlData.KEYCODE_SLOTS; i < props.keycodes.length; i++) {
            final int slotIdx = i;
            android.widget.LinearLayout row = new android.widget.LinearLayout(context);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            android.widget.LinearLayout.LayoutParams rlp = new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = (int) (4 * d);

            TextView label = new TextView(context);
            label.setText("Action " + (slotIdx + 1));
            label.setTextColor(0xCCFFFFFF);
            label.setTextSize(12);
            row.addView(label, new android.widget.LinearLayout.LayoutParams(
                    (int) (72 * d), ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView keyBtn = new TextView(context);
            int pos = positionForKeycode(props.keycodes[slotIdx]);
            keyBtn.setText(mAdapter != null && pos >= 0 && pos < mAdapter.getCount() ? String.valueOf(mAdapter.getItem(pos)) : "NONE");
            keyBtn.setTextColor(Color.WHITE);
            keyBtn.setTextSize(12);
            keyBtn.setGravity(android.view.Gravity.CENTER);
            keyBtn.setPadding((int) (8 * d), (int) (6 * d), (int) (8 * d), (int) (6 * d));
            android.graphics.drawable.GradientDrawable kbg = new android.graphics.drawable.GradientDrawable();
            kbg.setColor(0x28FFFFFF);
            kbg.setCornerRadius(6 * d);
            kbg.setStroke((int) d, com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper.alpha(accent, 170));
            keyBtn.setBackground(kbg);
            keyBtn.setOnClickListener(v -> {
                com.movtery.zalithlauncher.ui.dialog.KeyboardDialog kd =
                        new com.movtery.zalithlauncher.ui.dialog.KeyboardDialog(context);
                kd.setShowSpecialButtons(true).setOnKeycodeSelectListener(index -> {
                    if (mCurrentlyEditedButton == null) return;
                    ControlData p2 = mCurrentlyEditedButton.getProperties();
                    if (slotIdx < p2.keycodes.length) {
                        p2.keycodes[slotIdx] = keycodeForPosition(index);
                        rebuildInlineExtraActions();
                    }
                }).show();
            });
            row.addView(keyBtn, new android.widget.LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView remove = new TextView(context);
            remove.setText("Remove");
            remove.setTextColor(0xFFFF6B6B);
            remove.setTextSize(12);
            remove.setPadding((int) (8 * d), (int) (6 * d), (int) (2 * d), (int) (6 * d));
            remove.setOnClickListener(v -> {
                if (mCurrentlyEditedButton == null) return;
                ControlData p2 = mCurrentlyEditedButton.getProperties();
                if (p2.keycodes.length <= ControlData.KEYCODE_SLOTS) return;
                int[] next = new int[p2.keycodes.length - 1];
                int wi = 0;
                for (int k = 0; k < p2.keycodes.length; k++) {
                    if (k != slotIdx) next[wi++] = p2.keycodes[k];
                }
                p2.keycodes = next;
                updateMoreActionsText(next.length);
            });
            row.addView(remove);
            mExtraActionsContainer.addView(row, rlp);
        }
    }

    private void showMoreActions() {
        try {
            if (mCurrentlyEditedButton == null) return;
            final ControlData props = mCurrentlyEditedButton.getProperties();
            props.ensureKeycodeSlots();
            final java.util.ArrayList<Integer> extra = new java.util.ArrayList<>();
            for (int i = ControlData.KEYCODE_SLOTS; i < props.keycodes.length; i++) extra.add(props.keycodes[i]);

            final android.app.Dialog dialog = new android.app.Dialog(context, R.style.CustomDialogStyle);
            dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
            final float d = context.getResources().getDisplayMetrics().density;

            final android.widget.LinearLayout root = new android.widget.LinearLayout(context);
            root.setOrientation(android.widget.LinearLayout.VERTICAL);
            root.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (12 * d));

            final TextView title = new TextView(context);
            title.setText("More actions (7 and up)");
            title.setTextColor(Color.WHITE);
            title.setTextSize(16);
            root.addView(title);

            final android.widget.LinearLayout list = new android.widget.LinearLayout(context);
            list.setOrientation(android.widget.LinearLayout.VERTICAL);
            final android.widget.ScrollView scroll = new android.widget.ScrollView(context);
            scroll.addView(list);
            root.addView(scroll, new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            final Runnable commit = () -> {
                int[] arr = new int[ControlData.KEYCODE_SLOTS + extra.size()];
                System.arraycopy(props.keycodes, 0, arr, 0, ControlData.KEYCODE_SLOTS);
                for (int i = 0; i < extra.size(); i++) arr[ControlData.KEYCODE_SLOTS + i] = extra.get(i);
                props.keycodes = arr;
                updateMoreActionsText(arr.length);
            };

            final Runnable[] rebuild = new Runnable[1];
            rebuild[0] = () -> {
                list.removeAllViews();
                for (int i = 0; i < extra.size(); i++) {
                    final int index = i;
                    android.widget.LinearLayout row = new android.widget.LinearLayout(context);
                    row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                    row.setGravity(android.view.Gravity.CENTER_VERTICAL);

                    TextView label = new TextView(context);
                    label.setText("Action " + (ControlData.KEYCODE_SLOTS + index + 1));
                    label.setTextColor(0xCCFFFFFF);
                    row.addView(label, new android.widget.LinearLayout.LayoutParams(
                            (int) (80 * d), ViewGroup.LayoutParams.WRAP_CONTENT));

                    Spinner spinner = new Spinner(context);
                    spinner.setAdapter(mAdapter);
                    spinner.setSelection(positionForKeycode(extra.get(index)));
                    spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                        @Override
                        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                            if (index >= extra.size()) return;
                            extra.set(index, keycodeForPosition(position));
                            commit.run();
                        }

                        @Override
                        public void onNothingSelected(AdapterView<?> parent) {
                        }
                    });
                    row.addView(spinner, new android.widget.LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView remove = new TextView(context);
                    remove.setText("Remove");
                    remove.setTextColor(0xFFFF6B6B);
                    remove.setPadding((int) (10 * d), (int) (8 * d), (int) (4 * d), (int) (8 * d));
                    remove.setOnClickListener(v -> {
                        if (index < extra.size()) extra.remove(index);
                        commit.run();
                        rebuild[0].run();
                    });
                    row.addView(remove);
                    list.addView(row);
                }
            };
            rebuild[0].run();

            final TextView add = new TextView(context);
            add.setText("+ Add action");
            add.setTextColor(Color.WHITE);
            add.setGravity(android.view.Gravity.CENTER);
            add.setPadding(0, (int) (10 * d), 0, (int) (10 * d));
            add.setBackgroundResource(R.drawable.background_edit_box);
            add.setOnClickListener(v -> {
                if (ControlData.KEYCODE_SLOTS + extra.size() >= ControlData.MAX_KEYCODES) return;
                extra.add(0); // 0 = empty slot (GLFW_KEY_UNKNOWN)
                commit.run();
                rebuild[0].run();
                scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
            });
            android.widget.LinearLayout.LayoutParams alp = new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.topMargin = (int) (8 * d);
            root.addView(add, alp);

            final TextView done = new TextView(context);
            done.setText("Done");
            done.setTextColor(Color.WHITE);
            done.setGravity(android.view.Gravity.CENTER);
            done.setPadding(0, (int) (10 * d), 0, (int) (10 * d));
            done.setBackgroundResource(R.drawable.background_edit_box);
            done.setOnClickListener(v -> dialog.dismiss());
            android.widget.LinearLayout.LayoutParams dlp = new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = (int) (8 * d);
            root.addView(done, dlp);

            dialog.setContentView(root);
            android.view.Window w = dialog.getWindow();
            if (w != null) {
                int width = Math.min((int) (420 * d), (int) (context.getResources().getDisplayMetrics().widthPixels * 0.9f));
                int height = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.85f);
                w.setLayout(width, height);
            }
            dialog.show();
        } catch (Throwable t) {
            Logging.e("EditControlPopup", "More actions dialog failed: " + t);
        }
    }

    private void updateKeycodeText(int index, int finalI) {
        // Side note, spinner listeners are fired later than all the other ones.
        // Meaning the internalChanges bool is useless here.
        if (index < mSpecialArray.size()) {
            mCurrentlyEditedButton.getProperties().keycodes[finalI] = mKeycodeSpinners[finalI].getSelectedItemPosition() - mSpecialArray.size();
        } else {
            mCurrentlyEditedButton.getProperties().keycodes[finalI] = EfficientAndroidLWJGLKeycode.getValueByIndex(mKeycodeSpinners[finalI].getSelectedItemPosition() - mSpecialArray.size());
        }
        mKeycodeTextviews[finalI].setText((String) mKeycodeSpinners[finalI].getSelectedItem());
        if (mCurrentlyEditedButton != null && mCurrentlyEditedButton.getProperties().isDedicatedPvpSpecial()) {
            rebuildInlineExtraActions();
        }
    }

    private float safeParseFloat(String string) {
        float out = -1; // -1
        try {
            out = Float.parseFloat(string);
        } catch (NumberFormatException e) {
            Logging.e("EditControlPopup", e.toString());
        }
        return out;
    }

    public void setCurrentlyEditedButton(ControlInterface button) {
        if (mCurrentlyEditedButton != null)
            mCurrentlyEditedButton.getControlView().removeOnLayoutChangeListener(mLayoutChangedListener);
        mCurrentlyEditedButton = button;
        mCurrentlyEditedButton.getControlView().addOnLayoutChangeListener(mLayoutChangedListener);
    }
}
