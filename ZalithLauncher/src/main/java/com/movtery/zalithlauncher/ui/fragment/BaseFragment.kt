package com.movtery.zalithlauncher.ui.fragment

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import com.movtery.zalithlauncher.feature.theme.ScreenThemeHelper
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper
import net.kdt.pojavlaunch.progresskeeper.TaskCountListener

abstract class BaseFragment : Fragment, TaskCountListener {
    private var mIsTaskRunning: Boolean = false

    constructor() : super()

    constructor(contentLayoutId: Int) : super(contentLayoutId)

    open fun onBackPressed(): Boolean = true

    fun isTaskRunning() = mIsTaskRunning

    fun forceBack() {
        requireActivity().supportFragmentManager.popBackStackImmediate()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ScreenThemeHelper.applyThemeRecursive(view, requireContext())
    }

    override fun onResume() {
        super.onResume()
        view?.let { ScreenThemeHelper.applyThemeRecursive(it, requireContext()) }
    }

    override fun onStart() {
        super.onStart()
        ProgressKeeper.addTaskCountListener(this)
    }

    override fun onStop() {
        super.onStop()
        ProgressKeeper.removeTaskCountListener(this)
    }

    override fun onUpdateTaskCount(taskCount: Int) {
        this.mIsTaskRunning = taskCount != 0
    }
}