package com.livein.tenant.shared.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayout
import com.google.android.flexbox.JustifyContent
import kotlin.math.min

class PieChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : LinearLayout(context, attrs, defStyle) {

    private var slices: List<PieSlice> = emptyList()
    private var animationProgress: Float = 0f // Tracks animation progress
    private val legendContainer = FlexboxLayout(context).apply {
        layoutParams = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT
        ).apply { setPadding(16.dp, 16.dp, 16.dp, 16.dp) }
        flexDirection = FlexDirection.ROW
        flexWrap = FlexWrap.WRAP
        justifyContent = JustifyContent.CENTER
    }

    private val pieChartView = object : View(context) {
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (slices.isNotEmpty()) {
                drawPieChart(canvas)
                drawTotalAmount(canvas)
            }
        }

        private fun drawPieChart(canvas: Canvas) {
            val paint = Paint().apply {
                isAntiAlias = true
                style = Paint.Style.FILL
            }

            val totalAmount = slices.sumOf { it.amount.toDouble() }.toFloat()
            var startAngle = 0f
            val centerX = width / 2f
            val centerY = height / 2f
            val radius = min(width, height) / 2f * 0.9f
            val holeRadius = radius * 0.58f

            slices.forEach { slice ->
                val sliceAmount = slice.amount.toDouble().toFloat()
                val sweepAngle = (sliceAmount / totalAmount) * 360f * animationProgress
                paint.color = slice.color
                canvas.drawArc(
                    centerX - radius, centerY - radius,
                    centerX + radius, centerY + radius,
                    startAngle, sweepAngle, true, paint
                )
                startAngle += sweepAngle
            }

            // Draw the inner circle (hole)
            paint.color = Color.WHITE
            canvas.drawCircle(centerX, centerY, holeRadius, paint)
        }

        private fun drawTotalAmount(canvas: Canvas) {
            val totalAmount = slices.sumOf { it.amount.toDouble() }
            val textPaint = TextPaint().apply {
                color = Color.BLACK
                textSize = 60f
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) // Make text bold
            }
            canvas.drawText(
                "₹ " + totalAmount.toInt().toString(),
                width / 2f,
                height / 2f + textPaint.textSize / 4,
                textPaint
            )
        }

    }

    init {
        orientation = VERTICAL
        addView(pieChartView, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        addView(legendContainer)
    }

    fun setData(slices: List<PieSlice>) {
        this.slices = slices.mapIndexed { index, slice ->
            slice.copy(color = generateColor(index))
        }
        pieChartView.invalidate()
        generateLegends()
        animateChart()
    }

    private fun animateChart() {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L
            addUpdateListener { animation ->
                animationProgress = animation.animatedValue as Float
                pieChartView.invalidate()
            }
            start()
        }
    }

    private fun generateLegends() {
        legendContainer.removeAllViews()
        val totalAmount = slices.sumOf { it.amount.toDouble() }.toFloat()

        slices.chunked(2).forEach { row ->
            val legendRow = LinearLayout(context).apply {
                orientation = HORIZONTAL
                layoutParams = FlexboxLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                ).apply { setMargins(8.dp, 0.dp, 8.dp, 0.dp) }
            }

            row.forEach { slice ->
                val percentage = (slice.amount.toDouble() / totalAmount * 100).toInt()
                val legendItem = ConstraintLayout(context).apply {
                    layoutParams = LayoutParams(
                        0,
                        LayoutParams.WRAP_CONTENT,
                        1f
                    ).apply { setMargins(8.dp, 8.dp, 8.dp, 8.dp) }
                }

                val colorCircle = View(context).apply {
                    id = View.generateViewId()
                    layoutParams = ConstraintLayout.LayoutParams(8.dp, 8.dp).apply {
                        marginEnd = 8.dp
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(slice.color)
                    }
                }

                val label = TextView(context).apply {
                    id = View.generateViewId()
                    layoutParams = ConstraintLayout.LayoutParams(
                        0,
                        LayoutParams.WRAP_CONTENT
                    )
                    text = slice.label
                    setTextColor(Color.BLACK)
                    textSize = 14f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }

                val percentageText = TextView(context).apply {
                    id = View.generateViewId()
                    layoutParams = ConstraintLayout.LayoutParams(
                        LayoutParams.WRAP_CONTENT,
                        LayoutParams.WRAP_CONTENT
                    )
                    text = "${percentage}%"
                    setTextColor(Color.BLACK)
                    textSize = 14f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }

                legendItem.addView(colorCircle)
                legendItem.addView(label)
                legendItem.addView(percentageText)

                // Set up constraints
                val constraints = ConstraintSet()
                constraints.clone(legendItem)

                constraints.connect(colorCircle.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
                constraints.connect(colorCircle.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                constraints.connect(colorCircle.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)

                constraints.connect(label.id, ConstraintSet.START, colorCircle.id, ConstraintSet.END, 8.dp)
                constraints.connect(label.id, ConstraintSet.END, percentageText.id, ConstraintSet.START, 8.dp)
                constraints.connect(label.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                constraints.connect(label.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
                constraints.constrainWidth(label.id, ConstraintSet.MATCH_CONSTRAINT)

                constraints.connect(percentageText.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                constraints.connect(percentageText.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                constraints.connect(percentageText.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)

                constraints.applyTo(legendItem)

                legendRow.addView(legendItem)
            }

            legendContainer.addView(legendRow)
        }
    }


    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()

    private fun generateColor(index: Int): Int {
        val predefinedColors = listOf(
            Color.parseColor("#BCE893"),
            Color.parseColor("#01A7E1"),
            Color.parseColor("#556CFA"),
            Color.parseColor("#FEB13F"),
            Color.parseColor("#8A3169"),
            Color.parseColor("#E94867"),
            Color.parseColor("#9191E9")
        )
        return predefinedColors.getOrElse(index) { generateRandomColor() }
    }

    private fun generateRandomColor(): Int {
        val random = java.util.Random()
        return Color.rgb(
            random.nextInt(156) + 50,
            random.nextInt(156) + 50,
            random.nextInt(156) + 50
        )
    }
}


