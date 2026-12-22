package com.relateddigital.relateddigital_android.inapp.notification

import android.content.ClipData
import com.relateddigital.relateddigital_android.util.ClipboardUtils
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import kotlin.math.abs
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.bumptech.glide.load.MultiTransformation
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.GranularRoundedCorners
import com.google.gson.Gson
import com.relateddigital.relateddigital_android.R
import com.relateddigital.relateddigital_android.inapp.SafeColor
import com.relateddigital.relateddigital_android.RelatedDigital
import com.relateddigital.relateddigital_android.databinding.FragmentInAppNotificationLbBinding
import com.relateddigital.relateddigital_android.databinding.FragmentInAppNotificationLmBinding
import com.relateddigital.relateddigital_android.databinding.FragmentInAppNotificationLtBinding
import com.relateddigital.relateddigital_android.databinding.FragmentInAppNotificationRbBinding
import com.relateddigital.relateddigital_android.databinding.FragmentInAppNotificationRmBinding
import com.relateddigital.relateddigital_android.databinding.FragmentInAppNotificationRtBinding
import com.relateddigital.relateddigital_android.model.Drawer
import com.relateddigital.relateddigital_android.model.DrawerExtendedProps
import com.relateddigital.relateddigital_android.model.MailSubReport
import com.relateddigital.relateddigital_android.network.requestHandler.InAppActionClickRequest
import com.squareup.picasso.Picasso
import java.net.URI
import java.net.URISyntaxException

/**
 * A simple [Fragment] subclass.
 * Use the [InAppNotificationFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class InAppNotificationFragment : Fragment() {
    internal enum class PositionOnScreen {
        TOP, MIDDLE, BOTTOM
    }

    internal enum class Shape {
        CIRCLE, SHARP_EDGE, SOFT_EDGE
    }

    internal enum class ButtonFunction {
        COPY, REDIRECT, COPY_REDIRECT
    }

    private lateinit var bindingLt: FragmentInAppNotificationLtBinding
    private lateinit var bindingLm: FragmentInAppNotificationLmBinding
    private lateinit var bindingLb: FragmentInAppNotificationLbBinding
    private lateinit var bindingRt: FragmentInAppNotificationRtBinding
    private lateinit var bindingRm: FragmentInAppNotificationRmBinding
    private lateinit var bindingRb: FragmentInAppNotificationRbBinding

    private var response: Drawer? = null
    private var mExtendedProps: DrawerExtendedProps? = null
    private var isRight = true
    private lateinit var positionOnScreen: PositionOnScreen
    private var isTopToBottom = true
    private var isExpanded = false
    private var isSmallImage = false
    private var shape = Shape.SOFT_EDGE
    private var isArrow = false
    private var isMiniBackgroundImage = false
    private var isMaxiBackgroundImage = false
    private var staticCode = ""
    private var buttonFunction: ButtonFunction = ButtonFunction.COPY

    private var items: MutableList<DrawerExtendedProps> = mutableListOf()
    private var currentItemIndex = 0
    private val autoScrollHandler = Handler(Looper.getMainLooper())
    private var autoScrollRunnable: Runnable? = null
    private var minimizedDots: LinearLayout? = null
    private var maximizedDots: LinearLayout? = null
    private var isValid = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        response = if (savedInstanceState != null) {
            savedInstanceState.getSerializable("drawer") as Drawer?
        } else {
            requireArguments().getSerializable(ARG_PARAM1) as Drawer?
        }

        if (response == null) {
            Log.e(LOG_TAG, "The data could not get properly!")
            endFragment()
        } else {
            try {
                mExtendedProps = Gson().fromJson(
                    URI(response!!.getActionData()!!.getExtendedProps()).path,
                    DrawerExtendedProps::class.java
                )
                buildItems()
                isValid = true
            } catch (e: URISyntaxException) {
                e.printStackTrace()
                endFragment()
            } catch (e: Exception) {
                e.printStackTrace()
                endFragment()
            }
        }
    }

    /**
     * Collects the drawer items. A payload without `content_minimized_items` describes a single
     * item through the extended props and the action data, so it is turned into a one item list.
     */
    private fun buildItems() {
        val parsedItems = mExtendedProps!!.getItems()

        items = if (parsedItems.isNullOrEmpty()) {
            mutableListOf(mExtendedProps!!)
        } else {
            parsedItems.toMutableList()
        }

        for (item in items) {
            item.fillMissingContentFrom(response!!.getActionData())
        }

        currentItemIndex = 0
        mExtendedProps = items[0]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?): View {
        if (!isValid || response?.getActionData() == null) {
            endFragment()
            return View(requireContext())
        }
        val view: View

        isRight = response!!.getActionData()!!.getPos() != "topLeft" &&
                response!!.getActionData()!!.getPos() != "left" &&
                response!!.getActionData()!!.getPos() != "bottomLeft"

        positionOnScreen = if (response!!.getActionData()!!.getPos() == "topRight" ||
            response!!.getActionData()!!.getPos() == "topLeft"
        ) {
            PositionOnScreen.TOP
        } else if (response!!.getActionData()!!.getPos() == "right" ||
            response!!.getActionData()!!.getPos() == "left"
        ) {
            PositionOnScreen.MIDDLE
        } else {
            PositionOnScreen.BOTTOM
        }

        refreshItemFlags()

        shape = when(response!!.getActionData()!!.getShape()) {
            "circle" -> {
                Shape.CIRCLE
            }
            "roundedCorners" -> {
                Shape.SOFT_EDGE
            }
            else -> {
                Shape.SHARP_EDGE
            }
        }

        if (isRight) {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> {
                    bindingRt =
                        FragmentInAppNotificationRtBinding.inflate(inflater, container, false)
                    view = bindingRt.root
                }
                PositionOnScreen.MIDDLE -> {
                    bindingRm =
                        FragmentInAppNotificationRmBinding.inflate(inflater, container, false)
                    view = bindingRm.root
                }
                else -> {
                    bindingRb =
                        FragmentInAppNotificationRbBinding.inflate(inflater, container, false)
                    view = bindingRb.root
                }
            }
        } else {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> {
                    bindingLt =
                        FragmentInAppNotificationLtBinding.inflate(inflater, container, false)
                    view = bindingLt.root
                }
                PositionOnScreen.MIDDLE -> {
                    bindingLm =
                        FragmentInAppNotificationLmBinding.inflate(inflater, container, false)
                    view = bindingLm.root
                }
                else -> {
                    bindingLb =
                        FragmentInAppNotificationLbBinding.inflate(inflater, container, false)
                    view = bindingLb.root
                }
            }
        }

        setupInitialView()
        setupItemNavigation()
        startAutoScroll()
        return view
    }

    private fun setupInitialView() {
        if (isRight) {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> adjustRt()
                PositionOnScreen.MIDDLE -> adjustRm()
                else -> adjustRb()
            }
        } else {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> adjustLt()
                PositionOnScreen.MIDDLE -> adjustLm()
                else -> adjustLb()
            }
        }
    }

    /** Reads the flags that depend on the item that is currently shown. */
    private fun refreshItemFlags() {
        isTopToBottom = mExtendedProps!!.getMiniTextOrientation() == "topToBottom"
        isSmallImage = !mExtendedProps!!.getMiniImage().isNullOrEmpty()
        isArrow = !mExtendedProps!!.getArrowColor().isNullOrEmpty()
        isMiniBackgroundImage = !mExtendedProps!!.getMiniBackgroundImage().isNullOrEmpty()
        isMaxiBackgroundImage = !mExtendedProps!!.getMaxiBackgroundImage().isNullOrEmpty()
        // The redirect target, promo code and button behaviour are per item.
        buttonFunction = getButtonFunctionFromString(mExtendedProps!!.getButtonFunction())
        staticCode = mExtendedProps!!.getStaticCode() ?: ""
    }

    private fun hasMultipleItems(): Boolean {
        return items.size > 1
    }

    private fun minimizedContainer(): FrameLayout {
        val isCircle = shape == Shape.CIRCLE
        return if (isRight) {
            when (positionOnScreen) {
                PositionOnScreen.TOP ->
                    if (isCircle) bindingRt.smallCircleContainerRt else bindingRt.smallSquareContainerRt
                PositionOnScreen.MIDDLE ->
                    if (isCircle) bindingRm.smallCircleContainerRm else bindingRm.smallSquareContainerRm
                else ->
                    if (isCircle) bindingRb.smallCircleContainerRb else bindingRb.smallSquareContainerRb
            }
        } else {
            when (positionOnScreen) {
                PositionOnScreen.TOP ->
                    if (isCircle) bindingLt.smallCircleContainerLt else bindingLt.smallSquareContainerLt
                PositionOnScreen.MIDDLE ->
                    if (isCircle) bindingLm.smallCircleContainerLm else bindingLm.smallSquareContainerLm
                else ->
                    if (isCircle) bindingLb.smallCircleContainerLb else bindingLb.smallSquareContainerLb
            }
        }
    }

    private fun maximizedContainer(): FrameLayout {
        return if (isRight) {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> bindingRt.bigContainerRt
                PositionOnScreen.MIDDLE -> bindingRm.bigContainerRm
                else -> bindingRb.bigContainerRb
            }
        } else {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> bindingLt.bigContainerLt
                PositionOnScreen.MIDDLE -> bindingLm.bigContainerLm
                else -> bindingLb.bigContainerLb
            }
        }
    }

    private fun closeFrameLayout(): FrameLayout {
        return if (isRight) {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> bindingRt.closeFrameLayoutRt
                PositionOnScreen.MIDDLE -> bindingRm.closeFrameLayoutRm
                else -> bindingRb.closeFrameLayoutRb
            }
        } else {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> bindingLt.closeFrameLayoutLt
                PositionOnScreen.MIDDLE -> bindingLm.closeFrameLayoutLm
                else -> bindingLb.closeFrameLayoutLb
            }
        }
    }

    private fun closeButton(): View {
        return if (isRight) {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> bindingRt.closeButtonRt
                PositionOnScreen.MIDDLE -> bindingRm.closeButtonRm
                else -> bindingRb.closeButtonRb
            }
        } else {
            when (positionOnScreen) {
                PositionOnScreen.TOP -> bindingLt.closeButtonLt
                PositionOnScreen.MIDDLE -> bindingLm.closeButtonLm
                else -> bindingLb.closeButtonLb
            }
        }
    }

    private fun setupItemNavigation() {
        if (!hasMultipleItems()) {
            return
        }
        val isCircle = shape == Shape.CIRCLE
        // The half circle silhouette comes from a background that the text and image views
        // repeat at container size. Shrinking those views makes Android scale their copy of
        // the shape down, so its corners no longer line up and stick out of the circle near
        // the top. The strip therefore keeps its full height on that shape; its label is
        // centred and ends above the dots anyway.
        if (!isCircle) {
            reserveSpaceForDots(minimizedContainer())
        }
        reserveSpaceForDots(maximizedContainer())
        minimizedDots = addDots(
            minimizedContainer(),
            if (isCircle) CIRCLE_DOTS_BOTTOM_MARGIN_DP else DOTS_BOTTOM_MARGIN_DP
        )
        maximizedDots = addDots(maximizedContainer(), DOTS_BOTTOM_MARGIN_DP)
        if (isCircle) {
            moveDotsInsideHalfCircle(minimizedDots!!)
        }
        updateDots()
        addSwipeDetection(minimizedContainer(), horizontalOnly = true)
        addSwipeDetection(maximizedContainer())
    }

    private fun selectItem(index: Int) {
        if (!hasMultipleItems()) {
            return
        }
        val itemCount = items.size
        currentItemIndex = ((index % itemCount) + itemCount) % itemCount
        mExtendedProps = items[currentItemIndex]
        refreshItemFlags()

        // Rebuilding the view is what applies the new item; the adjust functions read
        // everything from mExtendedProps.
        setupInitialView()
        restoreExpandedState()
        updateDots()
        // Restart the countdown so a manual change is not followed by an immediate automatic one.
        startAutoScroll()
    }

    /** The adjust functions always collapse the drawer, so an open drawer has to be reopened. */
    private fun restoreExpandedState() {
        if (!isExpanded) {
            return
        }
        maximizedContainer().visibility = View.VISIBLE
        closeFrameLayout().visibility = View.VISIBLE
        closeButton().visibility = View.VISIBLE
    }

    /**
     * Shrinks the content so that it ends above the dots instead of sitting behind them.
     * The background image is the first child and is left alone so that it keeps filling the
     * container, which gives the dots a backdrop to sit on.
     */
    private fun reserveSpaceForDots(container: FrameLayout) {
        val reservedHeight = dpToPx(DOTS_RESERVED_DP)
        for (index in 1 until container.childCount) {
            val child = container.getChildAt(index)
            val params = child.layoutParams as? FrameLayout.LayoutParams ?: continue
            params.bottomMargin += reservedHeight
            child.layoutParams = params
        }
    }

    private fun addDots(container: FrameLayout, bottomMarginDp: Int): LinearLayout {
        val dots = LinearLayout(requireContext())
        dots.orientation = LinearLayout.HORIZONTAL
        dots.gravity = Gravity.CENTER

        val containerParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        containerParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        containerParams.bottomMargin = dpToPx(bottomMarginDp)
        dots.layoutParams = containerParams

        val dotSize = dpToPx(7)
        val halfSpacing = dpToPx(2)
        for (index in items.indices) {
            val dot = View(requireContext())
            val dotParams = LinearLayout.LayoutParams(dotSize, dotSize)
            dotParams.marginStart = halfSpacing
            dotParams.marginEnd = halfSpacing
            dot.layoutParams = dotParams
            dot.setOnClickListener { selectItem(index) }
            dots.addView(dot)
        }

        // Consumes taps that land between the dots so that the drawer does not open or close.
        dots.setOnClickListener { }
        container.addView(dots)
        return dots
    }

    /**
     * The half circle fills only part of its container: the flat edge runs along the screen edge
     * and the curve bulges out from there, so the shape gets narrower towards the top and bottom.
     * Dots centred on the container therefore fall outside the filled area. This shifts them
     * towards the flat edge, to the middle of the width the circle still has at their height.
     */
    private fun moveDotsInsideHalfCircle(dots: LinearLayout) {
        val radius = resources.getDimension(R.dimen.in_app_notification_small_radius)
        val containerHeight =
            resources.getDimension(R.dimen.in_app_notification_small_circle_height)

        // Distance from the centre of the circle down to the lowest point of the dots.
        val distanceFromCentre =
            (containerHeight / 2f - dpToPx(CIRCLE_DOTS_BOTTOM_MARGIN_DP)).coerceAtMost(radius)
        val widthAtDots =
            kotlin.math.sqrt((radius * radius - distanceFromCentre * distanceFromCentre)
                .coerceAtLeast(0f))
        val offset = ((radius - widthAtDots) / 2f).coerceAtLeast(0f)

        dots.translationX = if (isRight) offset else -offset
    }

    private fun updateDots() {
        updateDots(minimizedDots)
        updateDots(maximizedDots)
    }

    private fun updateDots(dots: LinearLayout?) {
        if (dots == null) {
            return
        }
        for (index in 0 until dots.childCount) {
            val background = GradientDrawable()
            background.shape = GradientDrawable.OVAL
            background.setColor(
                if (index == currentItemIndex) Color.WHITE else Color.argb(90, 255, 255, 255)
            )
            background.setStroke(dpToPx(1), Color.argb(64, 0, 0, 0))
            dots.getChildAt(index).background = background
        }
    }

    private fun addSwipeDetection(view: View, horizontalOnly: Boolean = false) {
        var startX = 0f
        var startY = 0f
        // The minimized strip is only about 48dp wide, so a swipe there has to be recognized
        // over a shorter distance than in the maximized panel.
        val threshold = dpToPx(if (horizontalOnly) 16 else 24)

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    false
                }
                MotionEvent.ACTION_UP -> {
                    val deltaX = event.x - startX
                    val deltaY = event.y - startY
                    val isHorizontal = horizontalOnly || abs(deltaX) >= abs(deltaY)
                    val travel = if (isHorizontal) deltaX else deltaY
                    if (abs(travel) > threshold) {
                        selectItem(currentItemIndex + if (travel < 0) 1 else -1)
                        // Consuming the event keeps the swipe from also toggling the drawer.
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    private fun startAutoScroll() {
        stopAutoScroll()
        if (!hasMultipleItems()) {
            return
        }
        val runnable = object : Runnable {
            override fun run() {
                if (!isAdded) {
                    return
                }
                if (isExpanded) {
                    // Paused while the drawer is open; check again on the next tick.
                    autoScrollHandler.postDelayed(this, AUTO_SCROLL_INTERVAL_MS)
                } else {
                    selectItem(currentItemIndex + 1)
                }
            }
        }
        autoScrollRunnable = runnable
        autoScrollHandler.postDelayed(runnable, AUTO_SCROLL_INTERVAL_MS)
    }

    private fun stopAutoScroll() {
        autoScrollRunnable?.let { autoScrollHandler.removeCallbacks(it) }
        autoScrollRunnable = null
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun getButtonFunctionFromString(functionName: String?): ButtonFunction {
        return when (functionName?.lowercase()) {
            "copy" -> ButtonFunction.COPY
            "redirect" -> ButtonFunction.REDIRECT
            else -> ButtonFunction.COPY_REDIRECT
        }
    }

    private fun copyStaticCodeToClipboard(staticCode: String?) {
        if (staticCode.isNullOrEmpty()) {
            return
        }
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipboardUtils.newSensitivePlainText("staticCode", staticCode)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(requireContext(), "Kod kopyalandı!", Toast.LENGTH_SHORT).show()
    }

    private fun adjustRt() {
        bindingRt.smallSquareContainerRt.visibility = View.VISIBLE
        bindingRt.smallCircleContainerRt.visibility = View.VISIBLE
        bindingRt.arrowSquareRt.visibility = View.VISIBLE
        bindingRt.arrowCircleRt.visibility = View.VISIBLE
        bindingRt.smallSquareTextRt.visibility = View.VISIBLE
        bindingRt.smallCircleTextRt.visibility = View.VISIBLE
        bindingRt.smallSquareImageRt.visibility = View.VISIBLE
        bindingRt.smallCircleImageRt.visibility = View.VISIBLE
        bindingRt.smallCircleBackgroundImageRt.visibility = View.VISIBLE
        bindingRt.smallSquareBackgroundImageRt.visibility = View.VISIBLE
        bindingRt.bigContainerRt.visibility = View.GONE
        bindingRt.closeFrameLayoutRt.visibility = View.GONE
        bindingRt.closeButtonRt.setOnClickListener { v -> endFragment() }

        when (shape) {
            Shape.SHARP_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Picasso.get().load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRt.smallSquareBackgroundImageRt)
                    }
                } else {
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        bindingRt.smallSquareContainerRt.setBackgroundColor(
                            SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white))
                        )
                    } else {
                        bindingRt.smallSquareContainerRt.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRt.smallSquareBackgroundImageRt.visibility = View.GONE
                }
                bindingRt.smallCircleContainerRt.visibility = View.GONE
            }
            Shape.SOFT_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(40f, 0f, 0f, 40f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRt.smallSquareBackgroundImageRt)
                    }
                } else {
                    bindingRt.smallSquareContainerRt.setBackgroundResource(R.drawable.rounded_corners_left)
                    bindingRt.smallSquareTextRt.setBackgroundResource(R.drawable.rounded_corners_left)
                    bindingRt.smallSquareImageRt.setBackgroundResource(R.drawable.rounded_corners_left)
                    val gd = bindingRt.smallSquareContainerRt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gd.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gd.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdText = bindingRt.smallSquareTextRt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdImage = bindingRt.smallSquareImageRt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRt.smallSquareBackgroundImageRt.visibility = View.GONE
                }
                bindingRt.smallCircleContainerRt.visibility = View.GONE
            }
            Shape.CIRCLE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(500f, 0f, 0f, 500f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRt.smallCircleBackgroundImageRt)
                    }
                } else {
                    bindingRt.smallCircleContainerRt.setBackgroundResource(R.drawable.left_half_circle)
                    bindingRt.smallCircleTextRt.setBackgroundResource(R.drawable.left_half_circle)
                    bindingRt.smallCircleImageRt.setBackgroundResource(R.drawable.left_half_circle)
                    val gdCircle = bindingRt.smallCircleContainerRt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircle.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircle.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleText = bindingRt.smallCircleTextRt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleImage = bindingRt.smallCircleImageRt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRt.smallCircleBackgroundImageRt.visibility = View.GONE
                }
                bindingRt.smallSquareContainerRt.visibility = View.GONE
            }
        }

        if (shape == Shape.CIRCLE) {
            if (!isArrow) {
                bindingRt.arrowCircleRt.visibility = View.GONE
            }
            if (isExpanded) {
                bindingRt.arrowCircleRt.text = getString(R.string.notification_left_arrow)
            } else {
                bindingRt.arrowCircleRt.text = getString(R.string.notification_right_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingRt.arrowCircleRt.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRt.arrowCircleRt.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                Glide.with(requireActivity())
                    .asBitmap()
                    .transform(
                        MultiTransformation(
                            CenterCrop(),
                            GranularRoundedCorners(500f, 0f, 0f, 500f)
                        )
                    )
                    .load(mExtendedProps!!.getMiniImage())
                    .into(bindingRt.smallCircleImageRt)
                bindingRt.smallCircleTextRt.visibility = View.GONE
            } else {
                bindingRt.smallCircleTextRt.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingRt.smallCircleTextRt.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingRt.smallCircleTextRt.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingRt.smallCircleTextRt.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingRt.smallCircleImageRt.visibility = View.GONE
                bindingRt.smallCircleTextRt.topDown = isTopToBottom
                bindingRt.smallCircleTextRt.isCircle = true
                bindingRt.smallCircleTextRt.isRight = isRight
            }
            bindingRt.smallCircleContainerRt.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingRt.closeFrameLayoutRt.visibility = View.GONE
                    bindingRt.closeButtonRt.visibility = View.GONE
                    bindingRt.bigContainerRt.visibility = View.GONE
                    bindingRt.arrowCircleRt.text = getString(R.string.notification_right_arrow)
                } else {
                    isExpanded = true
                    bindingRt.closeFrameLayoutRt.visibility = View.VISIBLE
                    bindingRt.closeButtonRt.visibility = View.VISIBLE
                    bindingRt.bigContainerRt.visibility = View.VISIBLE
                    bindingRt.arrowCircleRt.text = getString(R.string.notification_left_arrow)
                }
            }
        } else {
            if (!isArrow) {
                bindingRt.arrowSquareRt.visibility = View.GONE
            }
            if (isExpanded) {
                bindingRt.arrowSquareRt.text = getString(R.string.notification_left_arrow)
            } else {
                bindingRt.arrowSquareRt.text = getString(R.string.notification_right_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingRt.arrowSquareRt.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRt.arrowSquareRt.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                if (shape == Shape.SOFT_EDGE) {
                    Glide.with(requireActivity())
                        .asBitmap()
                        .transform(
                            MultiTransformation(
                                CenterCrop(),
                                GranularRoundedCorners(40f, 0f, 0f, 40f)
                            )
                        )
                        .load(mExtendedProps!!.getMiniImage())
                        .into(bindingRt.smallSquareImageRt)
                } else {
                    Picasso.get().load(mExtendedProps!!.getMiniImage())
                        .into(bindingRt.smallSquareImageRt)
                }
                bindingRt.smallSquareTextRt.visibility = View.GONE
            } else {
                bindingRt.smallSquareTextRt.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingRt.smallSquareTextRt.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingRt.smallSquareTextRt.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingRt.smallSquareTextRt.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingRt.smallSquareImageRt.visibility = View.GONE
                bindingRt.smallSquareTextRt.topDown = isTopToBottom
                bindingRt.smallCircleTextRt.isCircle = false
                bindingRt.smallCircleTextRt.isRight = isRight
            }
            bindingRt.smallSquareContainerRt.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingRt.closeFrameLayoutRt.visibility = View.GONE
                    bindingRt.closeButtonRt.visibility = View.GONE
                    bindingRt.bigContainerRt.visibility = View.GONE
                    bindingRt.arrowSquareRt.text = getString(R.string.notification_left_arrow)
                } else {
                    isExpanded = true
                    bindingRt.closeFrameLayoutRt.visibility = View.VISIBLE
                    bindingRt.closeButtonRt.visibility = View.VISIBLE
                    bindingRt.bigContainerRt.visibility = View.VISIBLE
                    bindingRt.arrowSquareRt.text = getString(R.string.notification_right_arrow)
                }
            }
        }

        if (isMaxiBackgroundImage) {
            Picasso.get().load(mExtendedProps!!.getMaxiBackgroundImage())
                .into(bindingRt.bigBackgroundImageRt)
        } else {
            if (!mExtendedProps!!.getMaxiBackgroundColor().isNullOrEmpty()) {
                bindingRt.bigContainerRt.setBackgroundColor(SafeColor.parse(mExtendedProps!!.getMaxiBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRt.bigContainerRt.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            bindingRt.bigBackgroundImageRt.visibility = View.GONE
        }

        if (!mExtendedProps!!.getMaxiImage().isNullOrEmpty()) {
            Picasso.get().load(mExtendedProps!!.getMaxiImage())
                .into(bindingRt.bigImageRt)
        }

        bindingRt.bigContainerRt.setOnClickListener {
            handleBigContainerClick()
        }
    }

    private fun adjustRm() {
        bindingRm.smallSquareContainerRm.visibility = View.VISIBLE
        bindingRm.smallCircleContainerRm.visibility = View.VISIBLE
        bindingRm.arrowSquareRm.visibility = View.VISIBLE
        bindingRm.arrowCircleRm.visibility = View.VISIBLE
        bindingRm.smallSquareTextRm.visibility = View.VISIBLE
        bindingRm.smallCircleTextRm.visibility = View.VISIBLE
        bindingRm.smallSquareImageRm.visibility = View.VISIBLE
        bindingRm.smallCircleImageRm.visibility = View.VISIBLE
        bindingRm.smallCircleBackgroundImageRm.visibility = View.VISIBLE
        bindingRm.smallSquareBackgroundImageRm.visibility = View.VISIBLE
        bindingRm.bigContainerRm.visibility = View.GONE
        bindingRm.closeFrameLayoutRm.visibility = View.GONE
        bindingRm.closeButtonRm.setOnClickListener { v -> endFragment() }


        when (shape) {
            Shape.SHARP_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Picasso.get().load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRm.smallSquareBackgroundImageRm)
                    }
                } else {
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        bindingRm.smallSquareContainerRm.setBackgroundColor(
                            SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white))
                        )
                    } else {
                        bindingRm.smallSquareContainerRm.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRm.smallSquareBackgroundImageRm.visibility = View.GONE
                }
                bindingRm.smallCircleContainerRm.visibility = View.GONE
            }
            Shape.SOFT_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(40f, 0f, 0f, 40f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRm.smallSquareBackgroundImageRm)
                    }
                } else {
                    bindingRm.smallSquareContainerRm.setBackgroundResource(R.drawable.rounded_corners_left)
                    bindingRm.smallSquareTextRm.setBackgroundResource(R.drawable.rounded_corners_left)
                    bindingRm.smallSquareImageRm.setBackgroundResource(R.drawable.rounded_corners_left)
                    val gd = bindingRm.smallSquareContainerRm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gd.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gd.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdText = bindingRm.smallSquareTextRm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdImage = bindingRm.smallSquareImageRm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRm.smallSquareBackgroundImageRm.visibility = View.GONE
                }
                bindingRm.smallCircleContainerRm.visibility = View.GONE
            }
            Shape.CIRCLE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(500f, 0f, 0f, 500f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRm.smallCircleBackgroundImageRm)
                    }
                } else {
                    bindingRm.smallCircleContainerRm.setBackgroundResource(R.drawable.left_half_circle)
                    bindingRm.smallCircleTextRm.setBackgroundResource(R.drawable.left_half_circle)
                    bindingRm.smallCircleImageRm.setBackgroundResource(R.drawable.left_half_circle)
                    val gdCircle = bindingRm.smallCircleContainerRm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircle.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircle.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleText = bindingRm.smallCircleTextRm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleImage = bindingRm.smallCircleImageRm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRm.smallCircleBackgroundImageRm.visibility = View.GONE
                }
                bindingRm.smallSquareContainerRm.visibility = View.GONE
            }
        }

        if (shape == Shape.CIRCLE) {
            if (!isArrow) {
                bindingRm.arrowCircleRm.visibility = View.GONE
            }
            if (isExpanded) {
                bindingRm.arrowCircleRm.text = getString(R.string.notification_left_arrow)
            } else {
                bindingRm.arrowCircleRm.text = getString(R.string.notification_right_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingRm.arrowCircleRm.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRm.arrowCircleRm.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                Glide.with(requireActivity())
                    .asBitmap()
                    .transform(
                        MultiTransformation(
                            CenterCrop(),
                            GranularRoundedCorners(500f, 0f, 0f, 500f)
                        )
                    )
                    .load(mExtendedProps!!.getMiniImage())
                    .into(bindingRm.smallCircleImageRm)
                bindingRm.smallCircleTextRm.visibility = View.GONE
            } else {
                bindingRm.smallCircleTextRm.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingRm.smallCircleTextRm.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingRm.smallCircleTextRm.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingRm.smallCircleTextRm.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingRm.smallCircleImageRm.visibility = View.GONE
                bindingRm.smallCircleTextRm.topDown = isTopToBottom
                bindingRm.smallCircleTextRm.isCircle = true
                bindingRm.smallCircleTextRm.isRight = isRight
            }
            bindingRm.smallCircleContainerRm.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingRm.closeFrameLayoutRm.visibility = View.GONE
                    bindingRm.closeButtonRm.visibility = View.GONE
                    bindingRm.bigContainerRm.visibility = View.GONE
                    bindingRm.arrowCircleRm.text = getString(R.string.notification_right_arrow)
                } else {
                    isExpanded = true
                    bindingRm.closeFrameLayoutRm.visibility = View.VISIBLE
                    bindingRm.closeButtonRm.visibility = View.VISIBLE
                    bindingRm.bigContainerRm.visibility = View.VISIBLE
                    bindingRm.arrowCircleRm.text = getString(R.string.notification_left_arrow)
                }
            }
        } else {
            if (!isArrow) {
                bindingRm.arrowSquareRm.visibility = View.GONE
            }
            if (isExpanded) {
                bindingRm.arrowSquareRm.text = getString(R.string.notification_left_arrow)
            } else {
                bindingRm.arrowSquareRm.text = getString(R.string.notification_right_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingRm.arrowSquareRm.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRm.arrowSquareRm.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                if (shape == Shape.SOFT_EDGE) {
                    Glide.with(requireActivity())
                        .asBitmap()
                        .transform(
                            MultiTransformation(
                                CenterCrop(),
                                GranularRoundedCorners(40f, 0f, 0f, 40f)
                            )
                        )
                        .load(mExtendedProps!!.getMiniImage())
                        .into(bindingRm.smallSquareImageRm)
                } else {
                    Picasso.get().load(mExtendedProps!!.getMiniImage())
                        .into(bindingRm.smallSquareImageRm)
                }
                bindingRm.smallSquareTextRm.visibility = View.GONE
            } else {
                bindingRm.smallSquareTextRm.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingRm.smallSquareTextRm.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingRm.smallSquareTextRm.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingRm.smallSquareTextRm.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingRm.smallSquareImageRm.visibility = View.GONE
                bindingRm.smallSquareTextRm.topDown = isTopToBottom
                bindingRm.smallCircleTextRm.isCircle = false
                bindingRm.smallCircleTextRm.isRight = isRight
            }
            bindingRm.smallSquareContainerRm.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingRm.closeFrameLayoutRm.visibility = View.GONE
                    bindingRm.closeButtonRm.visibility = View.GONE
                    bindingRm.bigContainerRm.visibility = View.GONE
                    bindingRm.arrowSquareRm.text = getString(R.string.notification_left_arrow)
                } else {
                    isExpanded = true
                    bindingRm.closeFrameLayoutRm.visibility = View.VISIBLE
                    bindingRm.closeButtonRm.visibility = View.VISIBLE
                    bindingRm.bigContainerRm.visibility = View.VISIBLE
                    bindingRm.arrowSquareRm.text = getString(R.string.notification_right_arrow)
                }
            }
        }

        if (isMaxiBackgroundImage) {
            Picasso.get().load(mExtendedProps!!.getMaxiBackgroundImage())
                .into(bindingRm.bigBackgroundImageRm)
        } else {
            if (!mExtendedProps!!.getMaxiBackgroundColor().isNullOrEmpty()) {
                bindingRm.bigContainerRm.setBackgroundColor(SafeColor.parse(mExtendedProps!!.getMaxiBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRm.bigContainerRm.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            bindingRm.bigBackgroundImageRm.visibility = View.GONE
        }

        if (!mExtendedProps!!.getMaxiImage().isNullOrEmpty()) {
            Picasso.get().load(mExtendedProps!!.getMaxiImage())
                .into(bindingRm.bigImageRm)
        }

        bindingRm.bigContainerRm.setOnClickListener {
            handleBigContainerClick()
        }
    }

    private fun adjustRb() {
        bindingRb.smallSquareContainerRb.visibility = View.VISIBLE
        bindingRb.smallCircleContainerRb.visibility = View.VISIBLE
        bindingRb.arrowSquareRb.visibility = View.VISIBLE
        bindingRb.arrowCircleRb.visibility = View.VISIBLE
        bindingRb.smallSquareTextRb.visibility = View.VISIBLE
        bindingRb.smallCircleTextRb.visibility = View.VISIBLE
        bindingRb.smallSquareImageRb.visibility = View.VISIBLE
        bindingRb.smallCircleImageRb.visibility = View.VISIBLE
        bindingRb.smallCircleBackgroundImageRb.visibility = View.VISIBLE
        bindingRb.smallSquareBackgroundImageRb.visibility = View.VISIBLE
        bindingRb.bigContainerRb.visibility = View.GONE
        bindingRb.closeFrameLayoutRb.visibility = View.GONE
        bindingRb.closeButtonRb.setOnClickListener { v -> endFragment() }

        when (shape) {
            Shape.SHARP_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Picasso.get().load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRb.smallSquareBackgroundImageRb)
                    }
                } else {
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        bindingRb.smallSquareContainerRb.setBackgroundColor(
                            SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white))
                        )
                    } else {
                        bindingRb.smallSquareContainerRb.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRb.smallSquareBackgroundImageRb.visibility = View.GONE
                }
                bindingRb.smallCircleContainerRb.visibility = View.GONE
            }
            Shape.SOFT_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(40f, 0f, 0f, 40f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRb.smallSquareBackgroundImageRb)
                    }
                } else {
                    bindingRb.smallSquareContainerRb.setBackgroundResource(R.drawable.rounded_corners_left)
                    bindingRb.smallSquareTextRb.setBackgroundResource(R.drawable.rounded_corners_left)
                    bindingRb.smallSquareImageRb.setBackgroundResource(R.drawable.rounded_corners_left)
                    val gd = bindingRb.smallSquareContainerRb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gd.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gd.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdText = bindingRb.smallSquareTextRb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdImage = bindingRb.smallSquareImageRb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRb.smallSquareBackgroundImageRb.visibility = View.GONE
                }
                bindingRb.smallCircleContainerRb.visibility = View.GONE
            }
            Shape.CIRCLE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(500f, 0f, 0f, 500f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingRb.smallCircleBackgroundImageRb)
                    }
                } else {
                    bindingRb.smallCircleContainerRb.setBackgroundResource(R.drawable.left_half_circle)
                    bindingRb.smallCircleTextRb.setBackgroundResource(R.drawable.left_half_circle)
                    bindingRb.smallCircleImageRb.setBackgroundResource(R.drawable.left_half_circle)
                    val gdCircle = bindingRb.smallCircleContainerRb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircle.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircle.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleText = bindingRb.smallCircleTextRb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleImage = bindingRb.smallCircleImageRb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingRb.smallCircleBackgroundImageRb.visibility = View.GONE
                }
                bindingRb.smallSquareContainerRb.visibility = View.GONE
            }
        }

        if (shape == Shape.CIRCLE) {
            if (!isArrow) {
                bindingRb.arrowCircleRb.visibility = View.GONE
            }
            if (isExpanded) {
                bindingRb.arrowCircleRb.text = getString(R.string.notification_left_arrow)
            } else {
                bindingRb.arrowCircleRb.text = getString(R.string.notification_right_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingRb.arrowCircleRb.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRb.arrowCircleRb.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                Glide.with(requireActivity())
                    .asBitmap()
                    .transform(
                        MultiTransformation(
                            CenterCrop(),
                            GranularRoundedCorners(500f, 0f, 0f, 500f)
                        )
                    )
                    .load(mExtendedProps!!.getMiniImage())
                    .into(bindingRb.smallCircleImageRb)
                bindingRb.smallCircleTextRb.visibility = View.GONE
            } else {
                bindingRb.smallCircleTextRb.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingRb.smallCircleTextRb.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingRb.smallCircleTextRb.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingRb.smallCircleTextRb.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingRb.smallCircleImageRb.visibility = View.GONE
                bindingRb.smallCircleTextRb.topDown = isTopToBottom
                bindingRb.smallCircleTextRb.isCircle = true
                bindingRb.smallCircleTextRb.isRight = isRight
            }
            bindingRb.smallCircleContainerRb.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingRb.closeFrameLayoutRb.visibility = View.GONE
                    bindingRb.closeButtonRb.visibility = View.GONE
                    bindingRb.bigContainerRb.visibility = View.GONE
                    bindingRb.arrowCircleRb.text = getString(R.string.notification_right_arrow)
                } else {
                    isExpanded = true
                    bindingRb.closeFrameLayoutRb.visibility = View.VISIBLE
                    bindingRb.closeButtonRb.visibility = View.VISIBLE
                    bindingRb.bigContainerRb.visibility = View.VISIBLE
                    bindingRb.arrowCircleRb.text = getString(R.string.notification_left_arrow)
                }
            }
        } else {
            if (!isArrow) {
                bindingRb.arrowSquareRb.visibility = View.GONE
            }
            if (isExpanded) {
                bindingRb.arrowSquareRb.text = getString(R.string.notification_left_arrow)
            } else {
                bindingRb.arrowSquareRb.text = getString(R.string.notification_right_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingRb.arrowSquareRb.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRb.arrowSquareRb.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                if (shape == Shape.SOFT_EDGE) {
                    Glide.with(requireActivity())
                        .asBitmap()
                        .transform(
                            MultiTransformation(
                                CenterCrop(),
                                GranularRoundedCorners(40f, 0f, 0f, 40f)
                            )
                        )
                        .load(mExtendedProps!!.getMiniImage())
                        .into(bindingRb.smallSquareImageRb)
                } else {
                    Picasso.get().load(mExtendedProps!!.getMiniImage())
                        .into(bindingRb.smallSquareImageRb)
                }
                bindingRb.smallSquareTextRb.visibility = View.GONE
            } else {
                bindingRb.smallSquareTextRb.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingRb.smallSquareTextRb.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingRb.smallSquareTextRb.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingRb.smallSquareTextRb.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingRb.smallSquareImageRb.visibility = View.GONE
                bindingRb.smallSquareTextRb.topDown = isTopToBottom
                bindingRb.smallCircleTextRb.isCircle = false
                bindingRb.smallCircleTextRb.isRight = isRight
            }
            bindingRb.smallSquareContainerRb.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingRb.closeFrameLayoutRb.visibility = View.GONE
                    bindingRb.closeButtonRb.visibility = View.GONE
                    bindingRb.bigContainerRb.visibility = View.GONE
                    bindingRb.arrowSquareRb.text = getString(R.string.notification_left_arrow)
                } else {
                    isExpanded = true
                    bindingRb.closeFrameLayoutRb.visibility = View.VISIBLE
                    bindingRb.closeButtonRb.visibility = View.VISIBLE
                    bindingRb.bigContainerRb.visibility = View.VISIBLE
                    bindingRb.arrowSquareRb.text = getString(R.string.notification_right_arrow)
                }
            }
        }

        if (isMaxiBackgroundImage) {
            Picasso.get().load(mExtendedProps!!.getMaxiBackgroundImage())
                .into(bindingRb.bigBackgroundImageRb)
        } else {
            if (!mExtendedProps!!.getMaxiBackgroundColor().isNullOrEmpty()) {
                bindingRb.bigContainerRb.setBackgroundColor(SafeColor.parse(mExtendedProps!!.getMaxiBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingRb.bigContainerRb.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            bindingRb.bigBackgroundImageRb.visibility = View.GONE
        }

        if (!mExtendedProps!!.getMaxiImage().isNullOrEmpty()) {
            Picasso.get().load(mExtendedProps!!.getMaxiImage())
                .into(bindingRb.bigImageRb)
        }

        bindingRb.bigContainerRb.setOnClickListener {
            handleBigContainerClick()
        }
    }

    private fun adjustLt() {
        bindingLt.smallSquareContainerLt.visibility = View.VISIBLE
        bindingLt.smallCircleContainerLt.visibility = View.VISIBLE
        bindingLt.arrowSquareLt.visibility = View.VISIBLE
        bindingLt.arrowCircleLt.visibility = View.VISIBLE
        bindingLt.smallSquareTextLt.visibility = View.VISIBLE
        bindingLt.smallCircleTextLt.visibility = View.VISIBLE
        bindingLt.smallSquareImageLt.visibility = View.VISIBLE
        bindingLt.smallCircleImageLt.visibility = View.VISIBLE
        bindingLt.smallCircleBackgroundImageLt.visibility = View.VISIBLE
        bindingLt.smallSquareBackgroundImageLt.visibility = View.VISIBLE
        bindingLt.bigContainerLt.visibility = View.GONE
        bindingLt.closeFrameLayoutLt.visibility = View.GONE
        bindingLt.closeButtonLt.setOnClickListener { v -> endFragment() }

        when (shape) {
            Shape.SHARP_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Picasso.get().load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLt.smallSquareBackgroundImageLt)
                    }
                } else {
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        bindingLt.smallSquareContainerLt.setBackgroundColor(
                            SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white))
                        )
                    } else {
                        bindingLt.smallSquareContainerLt.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLt.smallSquareBackgroundImageLt.visibility = View.GONE
                }
                bindingLt.smallCircleContainerLt.visibility = View.GONE
            }
            Shape.SOFT_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(0f, 40f, 40f, 0f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLt.smallSquareBackgroundImageLt)
                    }
                } else {
                    bindingLt.smallSquareContainerLt.setBackgroundResource(R.drawable.rounded_corners_right)
                    bindingLt.smallSquareTextLt.setBackgroundResource(R.drawable.rounded_corners_right)
                    bindingLt.smallSquareImageLt.setBackgroundResource(R.drawable.rounded_corners_right)
                    val gd = bindingLt.smallSquareContainerLt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gd.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gd.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdText = bindingLt.smallSquareTextLt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdImage = bindingLt.smallSquareImageLt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLt.smallSquareBackgroundImageLt.visibility = View.GONE
                }
                bindingLt.smallCircleContainerLt.visibility = View.GONE
            }
            Shape.CIRCLE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(0f, 500f, 500f, 0f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLt.smallCircleBackgroundImageLt)
                    }
                } else {
                    bindingLt.smallCircleContainerLt.setBackgroundResource(R.drawable.right_half_circle)
                    bindingLt.smallCircleTextLt.setBackgroundResource(R.drawable.right_half_circle)
                    bindingLt.smallCircleImageLt.setBackgroundResource(R.drawable.right_half_circle)
                    val gdCircle = bindingLt.smallCircleContainerLt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircle.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircle.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleText = bindingLt.smallCircleTextLt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleImage = bindingLt.smallCircleImageLt.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLt.smallCircleBackgroundImageLt.visibility = View.GONE
                }
                bindingLt.smallSquareContainerLt.visibility = View.GONE
            }
        }

        if (shape == Shape.CIRCLE) {
            if (!isArrow) {
                bindingLt.arrowCircleLt.visibility = View.GONE
            }
            if (isExpanded) {
                bindingLt.arrowCircleLt.text = getString(R.string.notification_right_arrow)
            } else {
                bindingLt.arrowCircleLt.text = getString(R.string.notification_left_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingLt.arrowCircleLt.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLt.arrowCircleLt.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                Glide.with(requireActivity())
                    .asBitmap()
                    .transform(
                        MultiTransformation(
                            CenterCrop(),
                            GranularRoundedCorners(0f, 500f, 500f, 0f)
                        )
                    )
                    .load(mExtendedProps!!.getMiniImage())
                    .into(bindingLt.smallCircleImageLt)
                bindingLt.smallCircleTextLt.visibility = View.GONE
            } else {
                bindingLt.smallCircleTextLt.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingLt.smallCircleTextLt.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingLt.smallCircleTextLt.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingLt.smallCircleTextLt.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingLt.smallCircleImageLt.visibility = View.GONE
                bindingLt.smallCircleTextLt.topDown = isTopToBottom
                bindingLt.smallCircleTextLt.isCircle = true
                bindingLt.smallCircleTextLt.isRight = isRight
            }
            bindingLt.smallCircleContainerLt.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingLt.closeFrameLayoutLt.visibility = View.GONE
                    bindingLt.closeButtonLt.visibility = View.GONE
                    bindingLt.bigContainerLt.visibility = View.GONE
                    bindingLt.arrowCircleLt.text = getString(R.string.notification_right_arrow)
                } else {
                    isExpanded = true
                    bindingLt.closeFrameLayoutLt.visibility = View.VISIBLE
                    bindingLt.closeButtonLt.visibility = View.VISIBLE
                    bindingLt.bigContainerLt.visibility = View.VISIBLE
                    bindingLt.arrowCircleLt.text = getString(R.string.notification_left_arrow)
                }
            }
        } else {
            if (!isArrow) {
                bindingLt.arrowSquareLt.visibility = View.GONE
            }
            if (isExpanded) {
                bindingLt.arrowSquareLt.text = getString(R.string.notification_right_arrow)
            } else {
                bindingLt.arrowSquareLt.text = getString(R.string.notification_left_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingLt.arrowSquareLt.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLt.arrowSquareLt.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                if (shape == Shape.SOFT_EDGE) {
                    Glide.with(requireActivity())
                        .asBitmap()
                        .transform(
                            MultiTransformation(
                                CenterCrop(),
                                GranularRoundedCorners(0f, 40f, 40f, 0f)
                            )
                        )
                        .load(mExtendedProps!!.getMiniImage())
                        .into(bindingLt.smallSquareImageLt)
                } else {
                    Picasso.get().load(mExtendedProps!!.getMiniImage())
                        .into(bindingLt.smallSquareImageLt)
                }
                bindingLt.smallSquareTextLt.visibility = View.GONE
            } else {
                bindingLt.smallSquareTextLt.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingLt.smallSquareTextLt.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingLt.smallSquareTextLt.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingLt.smallSquareTextLt.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingLt.smallSquareImageLt.visibility = View.GONE
                bindingLt.smallSquareTextLt.topDown = isTopToBottom
                bindingLt.smallCircleTextLt.isCircle = false
                bindingLt.smallCircleTextLt.isRight = isRight
            }
            bindingLt.smallSquareContainerLt.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingLt.closeFrameLayoutLt.visibility = View.GONE
                    bindingLt.closeButtonLt.visibility = View.GONE
                    bindingLt.bigContainerLt.visibility = View.GONE
                    bindingLt.arrowSquareLt.text = getString(R.string.notification_left_arrow)
                } else {
                    isExpanded = true
                    bindingLt.closeFrameLayoutLt.visibility = View.VISIBLE
                    bindingLt.closeButtonLt.visibility = View.VISIBLE
                    bindingLt.bigContainerLt.visibility = View.VISIBLE
                    bindingLt.arrowSquareLt.text = getString(R.string.notification_right_arrow)
                }
            }
        }

        if (isMaxiBackgroundImage) {
            Picasso.get().load(mExtendedProps!!.getMaxiBackgroundImage())
                .into(bindingLt.bigBackgroundImageLt)
        } else {
            if (!mExtendedProps!!.getMaxiBackgroundColor().isNullOrEmpty()) {
                bindingLt.bigContainerLt.setBackgroundColor(SafeColor.parse(mExtendedProps!!.getMaxiBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLt.bigContainerLt.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            bindingLt.bigBackgroundImageLt.visibility = View.GONE
        }

        if (!mExtendedProps!!.getMaxiImage().isNullOrEmpty()) {
            Picasso.get().load(mExtendedProps!!.getMaxiImage())
                .into(bindingLt.bigImageLt)
        }

        bindingLt.bigContainerLt.setOnClickListener {
            handleBigContainerClick()
        }
    }

    private fun adjustLm() {
        bindingLm.smallSquareContainerLm.visibility = View.VISIBLE
        bindingLm.smallCircleContainerLm.visibility = View.VISIBLE
        bindingLm.arrowSquareLm.visibility = View.VISIBLE
        bindingLm.arrowCircleLm.visibility = View.VISIBLE
        bindingLm.smallSquareTextLm.visibility = View.VISIBLE
        bindingLm.smallCircleTextLm.visibility = View.VISIBLE
        bindingLm.smallSquareImageLm.visibility = View.VISIBLE
        bindingLm.smallCircleImageLm.visibility = View.VISIBLE
        bindingLm.smallCircleBackgroundImageLm.visibility = View.VISIBLE
        bindingLm.smallSquareBackgroundImageLm.visibility = View.VISIBLE
        bindingLm.bigContainerLm.visibility = View.GONE
        bindingLm.closeFrameLayoutLm.visibility = View.GONE
        bindingLm.closeButtonLm.setOnClickListener { v -> endFragment() }

        when (shape) {
            Shape.SHARP_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Picasso.get().load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLm.smallSquareBackgroundImageLm)
                    }
                } else {
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        bindingLm.smallSquareContainerLm.setBackgroundColor(
                            SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white))
                        )
                    } else {
                        bindingLm.smallSquareContainerLm.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLm.smallSquareBackgroundImageLm.visibility = View.GONE
                }
                bindingLm.smallCircleContainerLm.visibility = View.GONE
            }
            Shape.SOFT_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(0f, 40f, 40f, 0f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLm.smallSquareBackgroundImageLm)
                    }
                } else {
                    bindingLm.smallSquareContainerLm.setBackgroundResource(R.drawable.rounded_corners_right)
                    bindingLm.smallSquareTextLm.setBackgroundResource(R.drawable.rounded_corners_right)
                    bindingLm.smallSquareImageLm.setBackgroundResource(R.drawable.rounded_corners_right)
                    val gd = bindingLm.smallSquareContainerLm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gd.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gd.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdText = bindingLm.smallSquareTextLm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdImage = bindingLm.smallSquareImageLm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLm.smallSquareBackgroundImageLm.visibility = View.GONE
                }
                bindingLm.smallCircleContainerLm.visibility = View.GONE
            }
            Shape.CIRCLE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(0f, 500f, 500f, 0f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLm.smallCircleBackgroundImageLm)
                    }
                } else {
                    bindingLm.smallCircleContainerLm.setBackgroundResource(R.drawable.right_half_circle)
                    bindingLm.smallCircleTextLm.setBackgroundResource(R.drawable.right_half_circle)
                    bindingLm.smallCircleImageLm.setBackgroundResource(R.drawable.right_half_circle)
                    val gdCircle = bindingLm.smallCircleContainerLm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircle.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircle.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleText = bindingLm.smallCircleTextLm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleImage = bindingLm.smallCircleImageLm.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLm.smallCircleBackgroundImageLm.visibility = View.GONE
                }
                bindingLm.smallSquareContainerLm.visibility = View.GONE
            }
        }

        if (shape == Shape.CIRCLE) {
            if (!isArrow) {
                bindingLm.arrowCircleLm.visibility = View.GONE
            }
            if (isExpanded) {
                bindingLm.arrowCircleLm.text = getString(R.string.notification_right_arrow)
            } else {
                bindingLm.arrowCircleLm.text = getString(R.string.notification_left_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingLm.arrowCircleLm.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLm.arrowCircleLm.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                Glide.with(requireActivity())
                    .asBitmap()
                    .transform(
                        MultiTransformation(
                            CenterCrop(),
                            GranularRoundedCorners(0f, 500f, 500f, 0f)
                        )
                    )
                    .load(mExtendedProps!!.getMiniImage())
                    .into(bindingLm.smallCircleImageLm)
                bindingLm.smallCircleTextLm.visibility = View.GONE
            } else {
                bindingLm.smallCircleTextLm.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingLm.smallCircleTextLm.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingLm.smallCircleTextLm.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingLm.smallCircleTextLm.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingLm.smallCircleImageLm.visibility = View.GONE
                bindingLm.smallCircleTextLm.topDown = isTopToBottom
                bindingLm.smallCircleTextLm.isCircle = true
                bindingLm.smallCircleTextLm.isRight = isRight
            }
            bindingLm.smallCircleContainerLm.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingLm.closeFrameLayoutLm.visibility = View.GONE
                    bindingLm.closeButtonLm.visibility = View.GONE
                    bindingLm.bigContainerLm.visibility = View.GONE
                    bindingLm.arrowCircleLm.text = getString(R.string.notification_right_arrow)
                } else {
                    isExpanded = true
                    bindingLm.closeFrameLayoutLm.visibility = View.VISIBLE
                    bindingLm.closeButtonLm.visibility = View.VISIBLE
                    bindingLm.bigContainerLm.visibility = View.VISIBLE
                    bindingLm.arrowCircleLm.text = getString(R.string.notification_left_arrow)
                }
            }
        } else {
            if (!isArrow) {
                bindingLm.arrowSquareLm.visibility = View.GONE
            }
            if (isExpanded) {
                bindingLm.arrowSquareLm.text = getString(R.string.notification_right_arrow)
            } else {
                bindingLm.arrowSquareLm.text = getString(R.string.notification_left_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingLm.arrowSquareLm.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLm.arrowSquareLm.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                if (shape == Shape.SOFT_EDGE) {
                    Glide.with(requireActivity())
                        .asBitmap()
                        .transform(
                            MultiTransformation(
                                CenterCrop(),
                                GranularRoundedCorners(0f, 40f, 40f, 0f)
                            )
                        )
                        .load(mExtendedProps!!.getMiniImage())
                        .into(bindingLm.smallSquareImageLm)
                } else {
                    Picasso.get().load(mExtendedProps!!.getMiniImage())
                        .into(bindingLm.smallSquareImageLm)
                }
                bindingLm.smallSquareTextLm.visibility = View.GONE
            } else {
                bindingLm.smallSquareTextLm.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingLm.smallSquareTextLm.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingLm.smallSquareTextLm.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingLm.smallSquareTextLm.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingLm.smallSquareImageLm.visibility = View.GONE
                bindingLm.smallSquareTextLm.topDown = isTopToBottom
                bindingLm.smallCircleTextLm.isCircle = false
                bindingLm.smallCircleTextLm.isRight = isRight
            }
            bindingLm.smallSquareContainerLm.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingLm.closeFrameLayoutLm.visibility = View.GONE
                    bindingLm.closeButtonLm.visibility = View.GONE
                    bindingLm.bigContainerLm.visibility = View.GONE
                    bindingLm.arrowSquareLm.text = getString(R.string.notification_left_arrow)
                } else {
                    isExpanded = true
                    bindingLm.closeFrameLayoutLm.visibility = View.VISIBLE
                    bindingLm.closeButtonLm.visibility = View.VISIBLE
                    bindingLm.bigContainerLm.visibility = View.VISIBLE
                    bindingLm.arrowSquareLm.text = getString(R.string.notification_right_arrow)
                }
            }
        }

        if (isMaxiBackgroundImage) {
            Picasso.get().load(mExtendedProps!!.getMaxiBackgroundImage())
                .into(bindingLm.bigBackgroundImageLm)
        } else {
            if (!mExtendedProps!!.getMaxiBackgroundColor().isNullOrEmpty()) {
                bindingLm.bigContainerLm.setBackgroundColor(SafeColor.parse(mExtendedProps!!.getMaxiBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLm.bigContainerLm.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            bindingLm.bigBackgroundImageLm.visibility = View.GONE
        }

        if (!mExtendedProps!!.getMaxiImage().isNullOrEmpty()) {
            Picasso.get().load(mExtendedProps!!.getMaxiImage())
                .into(bindingLm.bigImageLm)
        }

        bindingLm.bigContainerLm.setOnClickListener {
            handleBigContainerClick()
        }
    }

    private fun adjustLb() {
        bindingLb.smallSquareContainerLb.visibility = View.VISIBLE
        bindingLb.smallCircleContainerLb.visibility = View.VISIBLE
        bindingLb.arrowSquareLb.visibility = View.VISIBLE
        bindingLb.arrowCircleLb.visibility = View.VISIBLE
        bindingLb.smallSquareTextLb.visibility = View.VISIBLE
        bindingLb.smallCircleTextLb.visibility = View.VISIBLE
        bindingLb.smallSquareImageLb.visibility = View.VISIBLE
        bindingLb.smallCircleImageLb.visibility = View.VISIBLE
        bindingLb.smallCircleBackgroundImageLb.visibility = View.VISIBLE
        bindingLb.smallSquareBackgroundImageLb.visibility = View.VISIBLE
        bindingLb.bigContainerLb.visibility = View.GONE
        bindingLb.closeFrameLayoutLb.visibility = View.GONE
        bindingLb.closeButtonLb.setOnClickListener { v -> endFragment() }

        when (shape) {
            Shape.SHARP_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Picasso.get().load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLb.smallSquareBackgroundImageLb)
                    }
                } else {
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        bindingLb.smallSquareContainerLb.setBackgroundColor(
                            SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white))
                        )
                    } else {
                        bindingLb.smallSquareContainerLb.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLb.smallSquareBackgroundImageLb.visibility = View.GONE
                }
                bindingLb.smallCircleContainerLb.visibility = View.GONE
            }
            Shape.SOFT_EDGE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(0f, 40f, 40f, 0f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLb.smallSquareBackgroundImageLb)
                    }
                } else {
                    bindingLb.smallSquareContainerLb.setBackgroundResource(R.drawable.rounded_corners_right)
                    bindingLb.smallSquareTextLb.setBackgroundResource(R.drawable.rounded_corners_right)
                    bindingLb.smallSquareImageLb.setBackgroundResource(R.drawable.rounded_corners_right)
                    val gd = bindingLb.smallSquareContainerLb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gd.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gd.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdText = bindingLb.smallSquareTextLb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdImage = bindingLb.smallSquareImageLb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLb.smallSquareBackgroundImageLb.visibility = View.GONE
                }
                bindingLb.smallCircleContainerLb.visibility = View.GONE
            }
            Shape.CIRCLE -> {
                if (isMiniBackgroundImage) {
                    if (!isSmallImage) {
                        Glide.with(requireActivity())
                            .asBitmap()
                            .transform(
                                MultiTransformation(
                                    CenterCrop(),
                                    GranularRoundedCorners(0f, 500f, 500f, 0f)
                                )
                            )
                            .load(mExtendedProps!!.getMiniBackgroundImage())
                            .into(bindingLb.smallCircleBackgroundImageLb)
                    }
                } else {
                    bindingLb.smallCircleContainerLb.setBackgroundResource(R.drawable.right_half_circle)
                    bindingLb.smallCircleTextLb.setBackgroundResource(R.drawable.right_half_circle)
                    bindingLb.smallCircleImageLb.setBackgroundResource(R.drawable.right_half_circle)
                    val gdCircle = bindingLb.smallCircleContainerLb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircle.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircle.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleText = bindingLb.smallCircleTextLb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleText.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleText.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    val gdCircleImage = bindingLb.smallCircleImageLb.background as GradientDrawable
                    if (!mExtendedProps!!.getMiniBackgroundColor().isNullOrEmpty()) {
                        gdCircleImage.setColor(SafeColor.parse(mExtendedProps!!.getMiniBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
                    } else {
                        gdCircleImage.setColor(ContextCompat.getColor(requireContext(), R.color.white))
                    }
                    bindingLb.smallCircleBackgroundImageLb.visibility = View.GONE
                }
                bindingLb.smallSquareContainerLb.visibility = View.GONE
            }
        }

        if (shape == Shape.CIRCLE) {
            if (!isArrow) {
                bindingLb.arrowCircleLb.visibility = View.GONE
            }
            if (isExpanded) {
                bindingLb.arrowCircleLb.text = getString(R.string.notification_right_arrow)
            } else {
                bindingLb.arrowCircleLb.text = getString(R.string.notification_left_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingLb.arrowCircleLb.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLb.arrowCircleLb.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                Glide.with(requireActivity())
                    .asBitmap()
                    .transform(
                        MultiTransformation(
                            CenterCrop(),
                            GranularRoundedCorners(0f, 500f, 500f, 0f)
                        )
                    )
                    .load(mExtendedProps!!.getMiniImage())
                    .into(bindingLb.smallCircleImageLb)
                bindingLb.smallCircleTextLb.visibility = View.GONE
            } else {
                bindingLb.smallCircleTextLb.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingLb.smallCircleTextLb.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingLb.smallCircleTextLb.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingLb.smallCircleTextLb.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingLb.smallCircleImageLb.visibility = View.GONE
                bindingLb.smallCircleTextLb.topDown = isTopToBottom
                bindingLb.smallCircleTextLb.isCircle = true
                bindingLb.smallCircleTextLb.isRight = isRight
            }
            bindingLb.smallCircleContainerLb.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingLb.closeFrameLayoutLb.visibility = View.GONE
                    bindingLb.closeButtonLb.visibility = View.GONE
                    bindingLb.bigContainerLb.visibility = View.GONE
                    bindingLb.arrowCircleLb.text = getString(R.string.notification_right_arrow)
                } else {
                    isExpanded = true
                    bindingLb.closeFrameLayoutLb.visibility = View.VISIBLE
                    bindingLb.closeButtonLb.visibility = View.VISIBLE
                    bindingLb.bigContainerLb.visibility = View.VISIBLE
                    bindingLb.arrowCircleLb.text = getString(R.string.notification_left_arrow)
                }
            }
        } else {
            if (!isArrow) {
                bindingLb.arrowSquareLb.visibility = View.GONE
            }
            if (isExpanded) {
                bindingLb.arrowSquareLb.text = getString(R.string.notification_right_arrow)
            } else {
                bindingLb.arrowSquareLb.text = getString(R.string.notification_left_arrow)
            }
            if (!mExtendedProps!!.getArrowColor().isNullOrEmpty()) {
                bindingLb.arrowSquareLb.setTextColor(SafeColor.parse(mExtendedProps!!.getArrowColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLb.arrowSquareLb.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            if (isSmallImage) {
                if (shape == Shape.SOFT_EDGE) {
                    Glide.with(requireActivity())
                        .asBitmap()
                        .transform(
                            MultiTransformation(
                                CenterCrop(),
                                GranularRoundedCorners(0f, 40f, 40f, 0f)
                            )
                        )
                        .load(mExtendedProps!!.getMiniImage())
                        .into(bindingLb.smallSquareImageLb)
                } else {
                    Picasso.get().load(mExtendedProps!!.getMiniImage())
                        .into(bindingLb.smallSquareImageLb)
                }
                bindingLb.smallSquareTextLb.visibility = View.GONE
            } else {
                bindingLb.smallSquareTextLb.text =
                    mExtendedProps!!.getMiniText()
                if (!mExtendedProps!!.getMiniTextColor().isNullOrEmpty()) {
                    bindingLb.smallSquareTextLb.setTextColor(
                        SafeColor.parse(mExtendedProps!!.getMiniTextColor(), ContextCompat.getColor(requireContext(), R.color.white))
                    )
                } else {
                    bindingLb.smallSquareTextLb.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                }
                bindingLb.smallSquareTextLb.typeface = mExtendedProps!!.getMiniFontFamily(requireActivity())
                bindingLb.smallSquareImageLb.visibility = View.GONE
                bindingLb.smallSquareTextLb.topDown = isTopToBottom
                bindingLb.smallCircleTextLb.isCircle = false
                bindingLb.smallCircleTextLb.isRight = isRight
            }
            bindingLb.smallSquareContainerLb.setOnClickListener {
                if (isExpanded) {
                    isExpanded = false
                    bindingLb.closeFrameLayoutLb.visibility = View.GONE
                    bindingLb.closeButtonLb.visibility = View.GONE
                    bindingLb.bigContainerLb.visibility = View.GONE
                    bindingLb.arrowSquareLb.text = getString(R.string.notification_left_arrow)
                } else {
                    isExpanded = true
                    bindingLb.closeFrameLayoutLb.visibility = View.VISIBLE
                    bindingLb.closeButtonLb.visibility = View.VISIBLE
                    bindingLb.bigContainerLb.visibility = View.VISIBLE
                    bindingLb.arrowSquareLb.text = getString(R.string.notification_right_arrow)
                }
            }
        }

        if (isMaxiBackgroundImage) {
            Picasso.get().load(mExtendedProps!!.getMaxiBackgroundImage())
                .into(bindingLb.bigBackgroundImageLb)
        } else {
            if (!mExtendedProps!!.getMaxiBackgroundColor().isNullOrEmpty()) {
                bindingLb.bigContainerLb.setBackgroundColor(SafeColor.parse(mExtendedProps!!.getMaxiBackgroundColor(), ContextCompat.getColor(requireContext(), R.color.white)))
            } else {
                bindingLb.bigContainerLb.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
            bindingLb.bigBackgroundImageLb.visibility = View.GONE
        }

        if (!mExtendedProps!!.getMaxiImage().isNullOrEmpty()) {
            Picasso.get().load(mExtendedProps!!.getMaxiImage())
                .into(bindingLb.bigImageLb)
        }

        bindingLb.bigContainerLb.setOnClickListener {
            handleBigContainerClick()
        }
    }

    private fun handleBigContainerClick() {
        // Önce raporu gönder
        var report: MailSubReport?
        try {
            report = MailSubReport()
            report.impression = response!!.getActionData()!!.getReport()!!.getImpression()
            report.click = response!!.getActionData()!!.getReport()!!.getClick()
        } catch (e: Exception) {
            Log.e(LOG_TAG, "There is no report to send!")
            e.printStackTrace()
            report = null
        }
        if (report != null) {
            InAppActionClickRequest.createInAppActionClickRequest(requireActivity(), report)
        }

        // Belirlenen but-on fonksiyonuna göre işlem yap
        when (buttonFunction) {
            ButtonFunction.COPY -> {
                copyStaticCodeToClipboard(staticCode)
            }
            ButtonFunction.REDIRECT -> {
                performRedirect()
            }
            ButtonFunction.COPY_REDIRECT -> {
                copyStaticCodeToClipboard(staticCode)
                performRedirect()
            }
        }
    }

    private fun performRedirect() {
        // The link belongs to the item that is currently shown.
        val uriString = mExtendedProps!!.getAndroidLnk()

        // A registered callback takes over the navigation, so that the app can route deep
        // links itself. Opening the link here as well would navigate twice.
        val drawerCallback: DrawerClickCallback? = RelatedDigital.getDrawerClickCallback()
        if (drawerCallback != null) {
            drawerCallback.onDrawerClick(uriString, currentItemIndex, staticCode)
            return
        }

        if (!uriString.isNullOrEmpty()) {
            val uri: Uri
            try {
                uri = Uri.parse(uriString)
                val viewIntent = Intent(Intent.ACTION_VIEW, uri)
                requireActivity().startActivity(viewIntent)
            } catch (e: Exception) {
                Log.i(
                    LOG_TAG,
                    "Can't parse notification URI, will not take any action",
                    e
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (activity?.isChangingConfigurations == false) {
            endFragment()
        }
    }

    override fun onDestroyView() {
        stopAutoScroll()
        super.onDestroyView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable("drawer", response)
    }

    private fun endFragment() {
        if (activity != null) {
            requireActivity().supportFragmentManager.beginTransaction().remove(this@InAppNotificationFragment)
                .commitAllowingStateLoss()
        }
    }

    companion object {
        private const val LOG_TAG = "InAppNotification"
        private const val ARG_PARAM1 = "dataKey"
        private const val AUTO_SCROLL_INTERVAL_MS = 5000L

        /** Vertical space the dot row occupies at the bottom of a container. */
        private const val DOTS_RESERVED_DP = 18
        private const val DOTS_BOTTOM_MARGIN_DP = 6

        /**
         * The half circle tapers off towards its bottom edge, where it is too narrow to hold the
         * dots, so on that shape they sit a bit higher.
         */
        private const val CIRCLE_DOTS_BOTTOM_MARGIN_DP = 14

        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param model Parameter 1.
         * @return A new instance of fragment InAppNotificationFragment.
         */
        fun newInstance(model: Drawer): InAppNotificationFragment {
            val fragment = InAppNotificationFragment()
            val args = Bundle()
            args.putSerializable(ARG_PARAM1, model)
            fragment.arguments = args
            return fragment
        }
    }
}