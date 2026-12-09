/*
 * Copyright (C) 2026 Smart SMS Organizer Contributors
 *
 * This file is part of Smart SMS Organizer.
 *
 * Smart SMS Organizer is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package dev.octoshrimpy.quik.feature.onboarding

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import dagger.android.AndroidInjection
import dev.octoshrimpy.quik.R
import dev.octoshrimpy.quik.common.base.QkThemedActivity
import dev.octoshrimpy.quik.common.util.extensions.makeToast
import dev.octoshrimpy.quik.databinding.ActivityOnboardingBinding
import dev.octoshrimpy.quik.repository.DemoDataSeeder
import javax.inject.Inject

/**
 * First-launch guided tutorial showcasing Smart SMS Organizer's features, with an optional
 * toggle to seed isolated demo SMS across all categories (removable anytime in Settings).
 */
class OnboardingActivity : QkThemedActivity() {

    @Inject lateinit var demoDataSeeder: DemoDataSeeder

    private lateinit var binding: ActivityOnboardingBinding

    private data class Slide(
        val emoji: String,
        val badgeColorRes: Int,
        val titleRes: Int,
        val bodyRes: Int,
        val preview: String
    )

    private val slides = listOf(
        Slide(
            emoji = "📂",
            badgeColorRes = R.color.organizerPrimary,
            titleRes = R.string.onboarding_slide1_title,
            bodyRes = R.string.onboarding_slide1_body,
            preview = "Personal · Transactions · OTP · Offers · Spam\nLong-press any thread → Move to Category to teach custom rules."
        ),
        Slide(
            emoji = "🔑",
            badgeColorRes = R.color.categoryOtp,
            titleRes = R.string.onboarding_slide2_title,
            bodyRes = R.string.onboarding_slide2_body,
            preview = "AD-HDFCBK-T: Your OTP is 482916\n[ Copy 482916 ]  ·  Optional 24h auto-cleanup"
        ),
        Slide(
            emoji = "💳",
            badgeColorRes = R.color.categoryTransaction,
            titleRes = R.string.onboarding_slide3_title,
            bodyRes = R.string.onboarding_slide3_body,
            preview = "HDFC Bank ••4821 · Avl Bal ₹84,320.50\nUpcoming: IndiGo 6E-214 · Electricity Bill ₹1,840"
        ),
        Slide(
            emoji = "✨",
            badgeColorRes = R.color.categoryUpcoming,
            titleRes = R.string.onboarding_slide4_title,
            bodyRes = R.string.onboarding_slide4_body,
            preview = "Demo messages stay strictly inside the app and never modify your device SMS database. Remove them in 1 tap from Settings → Remove Demo SMS."
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        AndroidInjection.inject(this)
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.onboardingPager.adapter = SlideAdapter()
        binding.demoSmsSwitch.isChecked = !demoDataSeeder.hasDemoData()

        binding.onboardingPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateControls(position)
            }
        })

        binding.skipButton.setOnClickListener {
            finishOnboarding(seedDemo = false)
        }

        binding.nextButton.setOnClickListener {
            val current = binding.onboardingPager.currentItem
            if (current < slides.lastIndex) {
                binding.onboardingPager.currentItem = current + 1
            } else {
                finishOnboarding(seedDemo = binding.demoSmsSwitch.isChecked)
            }
        }

        updateControls(0)
    }

    private fun updateControls(position: Int) {
        val isLast = position == slides.lastIndex
        binding.demoToggleCard.visibility = if (isLast) View.VISIBLE else View.GONE
        binding.nextButton.setText(
            if (isLast) R.string.onboarding_get_started else R.string.onboarding_next
        )
        binding.skipButton.visibility = if (isLast) View.INVISIBLE else View.VISIBLE

        binding.dotsContainer.removeAllViews()
        val density = resources.displayMetrics.density
        slides.indices.forEach { idx ->
            val dot = View(this).apply {
                val size = ((if (idx == position) 10 else 7) * density).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = (5 * density).toInt()
                    marginEnd = (5 * density).toInt()
                }
                setBackgroundResource(R.drawable.circle_ripple)
                backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(
                        this@OnboardingActivity,
                        if (idx == position) R.color.organizerPrimary else R.color.categorySpam
                    )
                )
            }
            binding.dotsContainer.addView(dot)
        }
    }

    // Back press used to exit with hasCompletedOnboarding still false, so the tutorial
    // reappeared on every cold start. Treat back exactly like Skip.
    @Deprecated("Kept simple for this single-activity tutorial; API 33+ routing goes through the same path")
    override fun onBackPressed() {
        finishOnboarding(seedDemo = false)
    }

    private fun finishOnboarding(seedDemo: Boolean) {
        if (seedDemo) {
            demoDataSeeder.seedDemoData()
            makeToast(R.string.demo_sms_loaded_toast)
        }
        prefs.hasCompletedOnboarding.set(true)
        finish()
    }

    private inner class SlideAdapter : RecyclerView.Adapter<SlideVH>() {
        override fun getItemCount(): Int = slides.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SlideVH {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.onboarding_page_item, parent, false)
            return SlideVH(view)
        }

        override fun onBindViewHolder(holder: SlideVH, position: Int) {
            holder.bind(slides[position])
        }
    }

    private inner class SlideVH(view: View) : RecyclerView.ViewHolder(view) {
        private val badge: TextView = view.findViewById(R.id.slideBadge)
        private val title: TextView = view.findViewById(R.id.slideTitle)
        private val body: TextView = view.findViewById(R.id.slideBody)
        private val preview: TextView = view.findViewById(R.id.slidePreviewCard)

        fun bind(slide: Slide) {
            badge.text = slide.emoji
            badge.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this@OnboardingActivity, slide.badgeColorRes)
            )
            title.setText(slide.titleRes)
            body.setText(slide.bodyRes)
            preview.text = slide.preview
        }
    }
}
