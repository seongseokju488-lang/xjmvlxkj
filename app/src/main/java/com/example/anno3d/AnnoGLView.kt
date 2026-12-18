package com.example.anno3d

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.view.Choreographer
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.atan2

/**
 * Choreographer-paced OpenGL ES 2.0 TextureView with smooth multi-touch pan, pinch-zoom, and 2-finger yaw rotation.
 */
class AnnoGLTextureView(
    context: Context,
    val renderer: AnnoRenderer
) : TextureView(context), TextureView.SurfaceTextureListener, Choreographer.FrameCallback {

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var eglReady = false
    private var surfaceW = 1
    private var surfaceH = 1

    private var lastX = 0f
    private var lastY = 0f
    private var lastAngle = 0f
    private var isMultiTouch = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                renderer.zoomByScale(detector.scaleFactor)
                return true
            }
        }
    )

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                isMultiTouch = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) {
                    isMultiTouch = true
                    lastAngle = atan2(
                        (event.getY(1) - event.getY(0)).toDouble(),
                        (event.getX(1) - event.getX(0)).toDouble()
                    ).toFloat()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) {
                    val curAngle = atan2(
                        (event.getY(1) - event.getY(0)).toDouble(),
                        (event.getX(1) - event.getX(0)).toDouble()
                    ).toFloat()
                    var dAngle = curAngle - lastAngle
                    if (dAngle > Math.PI) dAngle -= (2.0 * Math.PI).toFloat()
                    if (dAngle < -Math.PI) dAngle += (2.0 * Math.PI).toFloat()
                    renderer.rotateByDelta(dAngle * 0.85f)
                    lastAngle = curAngle
                    isMultiTouch = true
                } else if (!isMultiTouch && !scaleDetector.isInProgress) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    renderer.panByScreenDelta(dx, dy)
                    lastX = event.x
                    lastY = event.y
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount <= 2) {
                    val stayIdx = if (event.actionIndex == 0) 1 else 0
                    if (stayIdx < event.pointerCount) {
                        lastX = event.getX(stayIdx)
                        lastY = event.getY(stayIdx)
                    }
                    isMultiTouch = false
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isMultiTouch = false
            }
        }
        return true
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
        if (initEgl(surface)) {
            renderer.onSurfaceCreated()
            renderer.onSurfaceChanged(surfaceW, surfaceH)
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
        if (eglReady) {
            EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
            renderer.onSurfaceChanged(surfaceW, surfaceH)
        }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        Choreographer.getInstance().removeFrameCallback(this)
        releaseEgl()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun doFrame(frameTimeNanos: Long) {
        if (!eglReady) return
        if (EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            renderer.onDrawFrame()
            EGL14.eglSwapBuffers(eglDisplay, eglSurface)
        }
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun initEgl(surface: SurfaceTexture): Boolean {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

        val configAttribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 24,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        var ok = EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0)
        if (!ok || numConfigs[0] == 0) {
            // Fallback to 16-bit depth if 24-bit is unavailable
            configAttribs[13] = 16
            ok = EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0)
        }
        if (!ok || numConfigs[0] == 0 || configs[0] == null) return false

        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) return false

        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], surface, intArrayOf(EGL14.EGL_NONE), 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) return false

        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return false
        eglReady = true
        return true
    }

    private fun releaseEgl() {
        eglReady = false
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglSurface = EGL14.EGL_NO_SURFACE
        eglContext = EGL14.EGL_NO_CONTEXT
        eglDisplay = EGL14.EGL_NO_DISPLAY
    }
}

@Composable
fun Anno3DSceneView(
    renderer: AnnoRenderer,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx -> AnnoGLTextureView(ctx, renderer) },
        modifier = modifier
    )
}
