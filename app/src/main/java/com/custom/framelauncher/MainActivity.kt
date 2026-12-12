package com.custom.framelauncher

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.app.ActivityCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: ConstraintLayout
    private lateinit var topBar: LinearLayout
    private lateinit var txtDay: TextView
    private lateinit var txtClock: TextView
    private lateinit var txtDate: TextView
    private lateinit var photoFrameBorder: FrameLayout
    private lateinit var slideshowImage: ImageView
    private lateinit var dockContainer: LinearLayout
    private lateinit var dockButtons: List<ImageButton>

    private val handler = Handler(Looper.getMainLooper())
    private var photoFiles: List<File> = emptyList()
    private var currentPhotoIndex = 0
    private var isDarkMode = false

    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClockAndDate()
            handler.postDelayed(this, 1000L)
        }
    }

    private val slideshowRunnable = object : Runnable {
        override fun run() {
            showNextPhoto()
            handler.postDelayed(this, 10000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemUI()
        setContentView(R.layout.activity_main)

        rootContainer = findViewById(R.id.rootContainer)
        topBar = findViewById(R.id.topBar)
        txtDay = findViewById(R.id.txtDay)
        txtClock = findViewById(R.id.txtClock)
        txtDate = findViewById(R.id.txtDate)
        photoFrameBorder = findViewById(R.id.photoFrameBorder)
        slideshowImage = findViewById(R.id.slideshowImage)
        dockContainer = findViewById(R.id.dockContainer)

        val btnNetflix = findViewById<ImageButton>(R.id.btnNetflix)
        val btnYoutube = findViewById<ImageButton>(R.id.btnYoutube)
        val btnVlc = findViewById<ImageButton>(R.id.btnVlc)
        val btnPs5 = findViewById<ImageButton>(R.id.btnPs5)
        val btnPs4 = findViewById<ImageButton>(R.id.btnPs4)
        val btnSettings = findViewById<ImageButton>(R.id.btnSettings)
        val btnDisplay = findViewById<ImageButton>(R.id.btnDisplay)
        val btnDarkMode = findViewById<ImageButton>(R.id.btnDarkMode)

        dockButtons = listOf(
            btnNetflix, btnYoutube, btnVlc, btnPs5,
            btnPs4, btnSettings, btnDisplay, btnDarkMode
        )

        dockButtons.forEach { btn ->
            btn.setOnFocusChangeListener { v, hasFocus ->
                v.isSelected = hasFocus
                v.animate()
                    .scaleX(if (hasFocus) 1.15f else 1.0f)
                    .scaleY(if (hasFocus) 1.15f else 1.0f)
                    .setDuration(140L)
                    .start()
            }
        }

        btnNetflix.setOnClickListener { openApp("com.netflix.ninja", "Netflix") }
        btnYoutube.setOnClickListener { openApp("com.google.android.youtube.tv", "YouTube") }
        btnVlc.setOnClickListener { openApp("org.videolan.vlc", "VLC") }
        btnPs5.setOnClickListener { switchHdmiInput(1) }
        btnPs4.setOnClickListener { switchHdmiInput(2) }
        btnSettings.setOnClickListener { startActivity(Intent("android.settings.SETTINGS")) }
        btnDisplay.setOnClickListener {
            try {
                startActivity(Intent("android.settings.DISPLAY_SETTINGS"))
            } catch (e: Exception) {
                startActivity(Intent("android.settings.SETTINGS"))
            }
        }
        btnDarkMode.setOnClickListener { toggleDarkMode() }

        ActivityCompat.requestPermissions(
            this,
            arrayOf(
                "android.permission.READ_EXTERNAL_STORAGE",
                "android.permission.READ_MEDIA_IMAGES"
            ),
            101
        )

        applyThemeColors()
        btnNetflix.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        hideSystemUI()
        loadWallpapers()
        handler.post(clockRunnable)
        handler.post(slideshowRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockRunnable)
        handler.removeCallbacks(slideshowRunnable)
    }

    private fun hideSystemUI() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = 5894
    }

    private fun updateClockAndDate() {
        val now = Date()
        txtDay.text = SimpleDateFormat("EEEE", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        txtClock.text = SimpleDateFormat("HH.mm", Locale.ENGLISH).format(now)
        txtDate.text = SimpleDateFormat("dd MMM yy", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
    }

    private fun loadWallpapers() {
        val folder = File(Environment.getExternalStorageDirectory(), "Wallpapers")
        if (!folder.exists()) {
            folder.mkdirs()
        }
        val validExtensions = listOf("jpg", "jpeg", "png", "webp")
        val files = folder.listFiles { file ->
            file.isFile && validExtensions.contains(file.extension.lowercase(Locale.ROOT))
        }
        photoFiles = files?.sortedBy { it.name } ?: emptyList()
    }

    private fun decodeOriginalBitmap(path: String): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOptions)

        val maxDim = 3840
        var sampleSize = 1
        while (boundsOptions.outWidth / sampleSize > maxDim || boundsOptions.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(path, decodeOptions)
    }

    private fun updateFrameToMatchBitmap(bitmap: Bitmap) {
        val rootW = rootContainer.width
        val rootH = rootContainer.height
        if (rootW <= 0 || rootH <= 0) {
            rootContainer.post { updateFrameToMatchBitmap(bitmap) }
            return
        }

        val topSpace = if (topBar.height > 0) topBar.height else (rootH * 0.115f).toInt()
        val bottomSpace = if (dockContainer.height > 0) dockContainer.height else (rootH * 0.072f).toInt()
        val verticalMargin = (rootH * 0.024f).toInt()
        val horizontalMargin = (rootW * 0.04f).toInt()

        val maxFrameW = (rootW - horizontalMargin * 2).coerceAtLeast(100)
        val maxFrameH = (rootH - topSpace - bottomSpace - verticalMargin * 2).coerceAtLeast(100)

        val padHorizontal = photoFrameBorder.paddingLeft + photoFrameBorder.paddingRight
        val padVertical = photoFrameBorder.paddingTop + photoFrameBorder.paddingBottom

        val availImgW = (maxFrameW - padHorizontal).coerceAtLeast(50).toFloat()
        val availImgH = (maxFrameH - padVertical).coerceAtLeast(50).toFloat()

        val imgAspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
        val boxAspect = availImgW / availImgH

        val targetImgW: Int
        val targetImgH: Int
        if (imgAspect > boxAspect) {
            targetImgW = availImgW.toInt()
            targetImgH = (availImgW / imgAspect).toInt()
        } else {
            targetImgH = availImgH.toInt()
            targetImgW = (availImgH * imgAspect).toInt()
        }

        val params = photoFrameBorder.layoutParams as ConstraintLayout.LayoutParams
        params.dimensionRatio = null
        params.matchConstraintPercentHeight = 1.0f
        params.width = targetImgW + padHorizontal
        params.height = targetImgH + padVertical
        photoFrameBorder.layoutParams = params
    }

    private fun showNextPhoto() {
        if (photoFiles.isEmpty()) {
            loadWallpapers()
            if (photoFiles.isEmpty()) return
        }
        if (currentPhotoIndex >= photoFiles.size) {
            currentPhotoIndex = 0
        }

        val file = photoFiles[currentPhotoIndex]
        currentPhotoIndex = (currentPhotoIndex + 1) % photoFiles.size

        val bitmap = decodeOriginalBitmap(file.absolutePath) ?: return

        slideshowImage.animate().cancel()
        if (slideshowImage.drawable == null) {
            updateFrameToMatchBitmap(bitmap)
            slideshowImage.alpha = 0f
            slideshowImage.setImageBitmap(bitmap)
            slideshowImage.animate()
                .alpha(1f)
                .setDuration(450L)
                .start()
        } else {
            slideshowImage.animate()
                .alpha(0f)
                .setDuration(350L)
                .withEndAction {
                    updateFrameToMatchBitmap(bitmap)
                    slideshowImage.setImageBitmap(bitmap)
                    slideshowImage.animate()
                        .alpha(1f)
                        .setDuration(450L)
                        .start()
                }
                .start()
        }
    }

    private fun toggleDarkMode() {
        isDarkMode = !isDarkMode
        applyThemeColors()
    }

    private fun applyThemeColors() {
        val bgHex = if (isDarkMode) "#19202D" else "#9E9589"
        val fgHex = if (isDarkMode) "#E6DFD2" else "#19202D"
        val frameHex = if (isDarkMode) "#E6DFD2" else "#FFFFFF"
        val dockHex = if (isDarkMode) "#99242D3D" else "#99FFFFFF"

        val bgColor = Color.parseColor(bgHex)
        val fgColor = Color.parseColor(fgHex)

        rootContainer.setBackgroundColor(bgColor)
        slideshowImage.setBackgroundColor(bgColor)
        photoFrameBorder.setBackgroundColor(Color.parseColor(frameHex))
        dockContainer.setBackgroundColor(Color.parseColor(dockHex))

        txtDay.setTextColor(fgColor)
        txtClock.setTextColor(fgColor)
        txtDate.setTextColor(fgColor)

        dockButtons.forEach { it.setColorFilter(fgColor) }
    }

    private fun openApp(packageName: String, label: String) {
        val intent = packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?: packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "$label is not installed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun switchHdmiInput(hdmiNumber: Int) {
        try {
            val tvManager = getSystemService("tv_input") as TvInputManager
            val allPassthrough = tvManager.tvInputList.filter { it.isPassthroughInput }
            val hdmiOnly = allPassthrough.filter { it.type == 1007 }.sortedBy { it.id }
            val searchPool = hdmiOnly.ifEmpty { allPassthrough }

            var targetInput: TvInputInfo? = searchPool.firstOrNull { input ->
                val label = input.loadLabel(this).toString()
                val customLabel = input.loadCustomLabel(this)?.toString() ?: ""
                val combined = "$label $customLabel"
                combined.contains("HDMI $hdmiNumber", ignoreCase = true) ||
                    combined.contains("HDMI$hdmiNumber", ignoreCase = true) ||
                    (hdmiNumber == 1 && combined.contains("PS5", ignoreCase = true)) ||
                    (hdmiNumber == 2 && combined.contains("PS4", ignoreCase = true))
            }

            if (targetInput == null) {
                targetInput = searchPool.firstOrNull {
                    it.id.endsWith("HW${hdmiNumber + 1}", ignoreCase = true)
                } ?: searchPool.getOrNull(hdmiNumber - 1)
            }

            if (targetInput == null) {
                Toast.makeText(this, "HDMI $hdmiNumber not detected", Toast.LENGTH_SHORT).show()
                return
            }

            val uri = TvContract.buildChannelUriForPassthroughInput(targetInput.id)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Unable to switch to HDMI $hdmiNumber", Toast.LENGTH_SHORT).show()
        }
    }
}
