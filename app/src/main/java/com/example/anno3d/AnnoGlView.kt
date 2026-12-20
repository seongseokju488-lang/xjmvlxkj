package com.example.anno3d

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.os.Build
import android.view.MotionEvent
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

@SuppressLint("ViewConstructor")
class AnnoGlView(context: Context) : GLSurfaceView(context) {

    val renderer: AnnoGlRenderer

    private var lastX = 0f
    private var lastY = 0f
    private var lastPinchDist = 0f
    private var lastPinchAngle = 0f
    private var isDragging = false

    init {
        setEGLContextClientVersion(2)
        // Use opaque surface format so SurfaceFlinger skips alpha blending on the fullscreen 3D view
        holder.setFormat(PixelFormat.OPAQUE)
        setEGLConfigChooser(DepthMsaaConfigChooser())
        preserveEGLContextOnPause = true
        renderer = AnnoGlRenderer(context.applicationContext)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    private class DepthMsaaConfigChooser : EGLConfigChooser {
        private fun isEmulator(): Boolean {
            val fp = Build.FINGERPRINT.lowercase()
            val hw = Build.HARDWARE.lowercase()
            val prod = Build.PRODUCT.lowercase()
            val model = Build.MODEL.lowercase()
            return fp.contains("generic") || fp.contains("emulator") ||
                hw.contains("ranchu") || hw.contains("goldfish") || hw.contains("cutf") ||
                prod.contains("sdk") || prod.contains("emulator") || prod.contains("cutf") ||
                model.contains("emulator") || model.contains("android sdk built for")
        }

        private fun getAttrib(egl: EGL10, display: EGLDisplay, cfg: EGLConfig, attr: Int): Int {
            val v = IntArray(1)
            return if (egl.eglGetConfigAttrib(display, cfg, attr, v)) v[0] else 0
        }

        private fun pickMatching(
            egl: EGL10,
            display: EGLDisplay,
            minDepth: Int,
            wantSamples: Int
        ): EGLConfig? {
            val spec = if (wantSamples > 0) {
                intArrayOf(
                    EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                    EGL10.EGL_RENDERABLE_TYPE, 4,
                    EGL10.EGL_CONFIG_CAVEAT, EGL10.EGL_NONE,
                    EGL10.EGL_RED_SIZE, 8,
                    EGL10.EGL_GREEN_SIZE, 8,
                    EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, minDepth,
                    EGL10.EGL_SAMPLE_BUFFERS, 1,
                    EGL10.EGL_SAMPLES, wantSamples,
                    EGL10.EGL_NONE
                )
            } else {
                intArrayOf(
                    EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                    EGL10.EGL_RENDERABLE_TYPE, 4,
                    EGL10.EGL_CONFIG_CAVEAT, EGL10.EGL_NONE,
                    EGL10.EGL_RED_SIZE, 8,
                    EGL10.EGL_GREEN_SIZE, 8,
                    EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, minDepth,
                    EGL10.EGL_NONE
                )
            }
            val num = IntArray(1)
            if (!egl.eglChooseConfig(display, spec, null, 0, num) || num[0] <= 0) return null
            val configs = arrayOfNulls<EGLConfig>(num[0])
            if (!egl.eglChooseConfig(display, spec, configs, configs.size, num)) return null
            for (cfg in configs) {
                if (cfg == null) continue
                val r = getAttrib(egl, display, cfg, EGL10.EGL_RED_SIZE)
                val g = getAttrib(egl, display, cfg, EGL10.EGL_GREEN_SIZE)
                val b = getAttrib(egl, display, cfg, EGL10.EGL_BLUE_SIZE)
                val a = getAttrib(egl, display, cfg, EGL10.EGL_ALPHA_SIZE)
                val d = getAttrib(egl, display, cfg, EGL10.EGL_DEPTH_SIZE)
                val samples = getAttrib(egl, display, cfg, EGL10.EGL_SAMPLES)
                val caveat = getAttrib(egl, display, cfg, EGL10.EGL_CONFIG_CAVEAT)
                if (r == 8 && g == 8 && b == 8 && a == 8 && d >= minDepth && caveat == EGL10.EGL_NONE) {
                    if (wantSamples == 0 && samples == 0) return cfg
                    if (wantSamples > 0 && samples == wantSamples) return cfg
                }
            }
            return null
        }

        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            // On emulators, software MSAA causes >1000ms SurfaceSyncGroup frame stalls;
            // use crisp hardware-fast 24-bit depth + anisotropic filtering instead.
            if (!isEmulator()) {
                pickMatching(egl, display, minDepth = 24, wantSamples = 2)?.let { return it }
            }
            pickMatching(egl, display, minDepth = 24, wantSamples = 0)?.let { return it }
            pickMatching(egl, display, minDepth = 16, wantSamples = 0)?.let { return it }

            // Ultimate compatibility fallback without caveat filter
            val fallback = intArrayOf(
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE
            )
            val num = IntArray(1)
            val configs = arrayOfNulls<EGLConfig>(1)
            if (egl.eglChooseConfig(display, fallback, configs, 1, num) && configs[0] != null) {
                return configs[0]!!
            }
            throw IllegalStateException("No compatible EGLConfig found for OpenGL ES 2.0")
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isDragging = true
                lastX = e.x
                lastY = e.y
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (e.pointerCount >= 2) {
                    isDragging = false
                    val dx = e.getX(1) - e.getX(0)
                    val dy = e.getY(1) - e.getY(0)
                    lastPinchDist = hypot(dx, dy)
                    lastPinchAngle = atan2(dy, dx)
                    lastX = (e.getX(0) + e.getX(1)) * 0.5f
                    lastY = (e.getY(0) + e.getY(1)) * 0.5f
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount == 1 && isDragging) {
                    val cx = e.x
                    val cy = e.y
                    renderer.panBy(cx - lastX, cy - lastY)
                    lastX = cx
                    lastY = cy
                } else if (e.pointerCount >= 2) {
                    val dx = e.getX(1) - e.getX(0)
                    val dy = e.getY(1) - e.getY(0)
                    val dist = hypot(dx, dy)
                    val angle = atan2(dy, dx)
                    if (lastPinchDist > 12f && dist > 12f) {
                        renderer.zoomBy(lastPinchDist / dist)
                    }
                    var dAng = angle - lastPinchAngle
                    if (dAng > PI) dAng -= (2.0 * PI).toFloat()
                    if (dAng < -PI) dAng += (2.0 * PI).toFloat()
                    renderer.rotateBy(-dAng * 0.85f)
                    lastPinchDist = dist
                    lastPinchAngle = angle

                    val midX = (e.getX(0) + e.getX(1)) * 0.5f
                    val midY = (e.getY(0) + e.getY(1)) * 0.5f
                    renderer.panBy((midX - lastX) * 0.7f, (midY - lastY) * 0.7f)
                    lastX = midX
                    lastY = midY
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                lastPinchDist = 0f
            }
            MotionEvent.ACTION_POINTER_UP -> {
                isDragging = false
                lastPinchDist = 0f
            }
        }
        return true
    }
}
