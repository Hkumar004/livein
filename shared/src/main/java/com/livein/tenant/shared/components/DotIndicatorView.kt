package com.livein.tenant.shared.components

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import com.livein.tenant.shared.R

class DotIndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    // List to keep track of dot ImageViews
    private val dots = mutableListOf<ImageView>()

    init {
        orientation = HORIZONTAL
    }

    /**
     * Initialize the dot indicators with the given count.
     */
    fun setupDots(count: Int) {
        removeAllViews()
        dots.clear()

        // Hide view if there's only one or zero elements
        if (count <= 1) {
            visibility = View.GONE
            return
        }
        visibility = View.VISIBLE

        // Add dots programmatically
        for (i in 0 until count) {
            val dot = ImageView(context).apply {
                setImageResource(R.drawable.dot_selector)
                val params = LayoutParams(
                    LayoutParams.WRAP_CONTENT,
                    LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(8, 0, 8, 0)
                }
                layoutParams = params
            }
            addView(dot)
            dots.add(dot)
        }
        updateSelectedDot(0)
    }

    /**
     * Update the selected dot (typically called when the RecyclerView scrolls)
     */
    fun updateSelectedDot(position: Int) {
        dots.forEachIndexed { index, imageView ->
            imageView.isSelected = index == position
        }
    }
}
