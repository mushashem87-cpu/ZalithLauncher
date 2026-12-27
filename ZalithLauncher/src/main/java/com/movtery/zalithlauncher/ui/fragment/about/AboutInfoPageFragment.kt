package com.movtery.zalithlauncher.ui.fragment.about

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewpager2.widget.ViewPager2
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.databinding.FragmentAboutInfoPageBinding
import com.movtery.zalithlauncher.utils.ZHTools

class AboutInfoPageFragment() : Fragment(R.layout.fragment_about_info_page) {
    private lateinit var binding: FragmentAboutInfoPageBinding
    private var parentPager2: ViewPager2? = null

    constructor(parentPager: ViewPager2): this() {
        this.parentPager2 = parentPager
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentAboutInfoPageBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.apply {
            dec1.text = getString(R.string.about_dec1)
            dec2.text = getString(R.string.about_dec2)
            tiktokButton.setOnClickListener {
                ZHTools.openLink(requireActivity(), "https://www.tiktok.com/@cloudflareiq")
            }
            cryogenicRepositoryButton.setOnClickListener {
                ZHTools.openLink(requireActivity(), "https://github.com/RussoViller/Cryogenic-Launcher")
            }
        }
    }
}
