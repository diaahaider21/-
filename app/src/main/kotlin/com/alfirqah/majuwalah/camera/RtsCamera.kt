package com.alfirqah.majuwalah.camera

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.Ray
import kotlin.math.cos
import kotlin.math.sin

/**
 * Classic top-down angled RTS camera with smooth interpolation, zoom, yaw rotation,
 * boundary clamping, touch gestures, and keyboard/mouse testing controls.
 */
class RtsCamera(
    viewportWidth: Float,
    viewportHeight: Float,
    private val minX: Float,
    private val maxX: Float,
    private val minZ: Float,
    private val maxZ: Float
) {
    val camera: PerspectiveCamera = PerspectiveCamera(48f, viewportWidth, viewportHeight).apply {
        near = 0.8f
        far = 320f
    }

    val focusTarget = Vector3(-34f, 0f, 34f)
    private val desiredFocus = Vector3(-34f, 0f, 34f)

    var distance: Float = 42f
        private set
    private var desiredDistance: Float = 42f

    var yawDegrees: Float = -38f
        private set
    private var desiredYawDegrees: Float = -38f

    var pitchDegrees: Float = 52f
        private set

    var speedMultiplier: Float = 1.0f

    private val minDistance = 16f
    private val maxDistance = 92f

    init {
        snapTo(desiredFocus.x, desiredFocus.z)
    }

    fun resize(width: Int, height: Int) {
        camera.viewportWidth = width.toFloat()
        camera.viewportHeight = height.toFloat().coerceAtLeast(1f)
        camera.update()
    }

    fun snapTo(worldX: Float, worldZ: Float) {
        desiredFocus.set(
            worldX.coerceIn(minX, maxX),
            0f,
            worldZ.coerceIn(minZ, maxZ)
        )
        focusTarget.set(desiredFocus)
        distance = desiredDistance
        yawDegrees = desiredYawDegrees
        applyCameraTransform()
    }

    fun focusOn(worldX: Float, worldZ: Float) {
        desiredFocus.set(
            worldX.coerceIn(minX, maxX),
            0f,
            worldZ.coerceIn(minZ, maxZ)
        )
    }

    /**
     * Pans camera relative to current camera yaw in screen-space delta.
     */
    fun panByScreenDelta(deltaX: Float, deltaY: Float) {
        val zoomScale = (distance / 42f).coerceIn(0.45f, 2.2f)
        val factor = 0.065f * zoomScale * speedMultiplier

        val yawRad = yawDegrees * MathUtils.degreesToRadians
        val forwardX = -sin(yawRad)
        val forwardZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)

        val moveX = (-deltaX * rightX + deltaY * forwardX) * factor
        val moveZ = (-deltaX * rightZ + deltaY * forwardZ) * factor

        desiredFocus.x = (desiredFocus.x + moveX).coerceIn(minX, maxX)
        desiredFocus.z = (desiredFocus.z + moveZ).coerceIn(minZ, maxZ)
    }

    fun zoomBy(delta: Float) {
        desiredDistance = (desiredDistance + delta).coerceIn(minDistance, maxDistance)
    }

    fun rotateBy(deltaDegrees: Float) {
        desiredYawDegrees = (desiredYawDegrees + deltaDegrees) % 360f
    }

    fun update(deltaTime: Float) {
        handleKeyboardDebugControls(deltaTime)

        val lerpAlpha = (deltaTime * 10f).coerceIn(0f, 1f)
        focusTarget.lerp(desiredFocus, lerpAlpha)
        distance = MathUtils.lerp(distance, desiredDistance, lerpAlpha)
        yawDegrees = MathUtils.lerpAngleDeg(yawDegrees, desiredYawDegrees, lerpAlpha)

        applyCameraTransform()
    }

    private fun handleKeyboardDebugControls(dt: Float) {
        val panSpeed = 36f * (distance / 42f) * speedMultiplier * dt
        var dx = 0f
        var dz = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) dx -= 1f
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) dx += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP)) dz += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) dz -= 1f

        if (dx != 0f || dz != 0f) {
            val yawRad = yawDegrees * MathUtils.degreesToRadians
            val forwardX = -sin(yawRad)
            val forwardZ = -cos(yawRad)
            val rightX = cos(yawRad)
            val rightZ = -sin(yawRad)
            desiredFocus.x = (desiredFocus.x + (dx * rightX + dz * forwardX) * panSpeed).coerceIn(minX, maxX)
            desiredFocus.z = (desiredFocus.z + (dx * rightZ + dz * forwardZ) * panSpeed).coerceIn(minZ, maxZ)
        }

        if (Gdx.input.isKeyPressed(Input.Keys.Q)) rotateBy(-65f * dt)
        if (Gdx.input.isKeyPressed(Input.Keys.E)) rotateBy(65f * dt)
        if (Gdx.input.isKeyPressed(Input.Keys.Z)) zoomBy(-30f * dt)
        if (Gdx.input.isKeyPressed(Input.Keys.X)) zoomBy(30f * dt)
    }

    private fun applyCameraTransform() {
        val pitchRad = pitchDegrees * MathUtils.degreesToRadians
        val yawRad = yawDegrees * MathUtils.degreesToRadians

        val horizontalDist = distance * cos(pitchRad)
        val verticalDist = distance * sin(pitchRad)

        val camX = focusTarget.x + sin(yawRad) * horizontalDist
        val camY = focusTarget.y + verticalDist
        val camZ = focusTarget.z + cos(yawRad) * horizontalDist

        camera.position.set(camX, camY, camZ)
        camera.lookAt(focusTarget.x, focusTarget.y, focusTarget.z)
        camera.up.set(0f, 1f, 0f)
        camera.update()
    }

    fun getPickRay(screenX: Float, screenY: Float): Ray {
        return camera.getPickRay(screenX, screenY)
    }
}
