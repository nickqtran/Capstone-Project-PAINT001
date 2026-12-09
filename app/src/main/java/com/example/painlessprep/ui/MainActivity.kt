package com.example.painlessprep.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.example.painlessprep.navigation.AppNavHost
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.painlessprep.model.WindowData
import com.example.painlessprep.processor.OpenCVProcessor
import com.example.painlessprep.viewmodel.DatabaseViewModel
import com.example.painlessprep.viewmodel.MainViewModel
import org.opencv.android.CameraBridgeViewBase
import org.opencv.android.JavaCameraView
import org.opencv.android.OpenCVLoader
import org.opencv.core.*
import com.example.painlessprep.ui.theme.PainlessPrepTheme

/**
 * Main Activity host for the PainlessPrep application.
 *
 * Responsibilities:
 * - Initializes OpenCV native runtime libraries.
 * - Hosts Jetpack Compose navigation via [AppNavHost].
 * - Implements OpenCV's [CameraBridgeViewBase.CvCameraViewListener2] to process camera frames in real time.
 * - Handles camera runtime permissions and feeds frames to [OpenCVProcessor] for calibration and measurement.
 */
class MainActivity : AppCompatActivity(), CameraBridgeViewBase.CvCameraViewListener2 {

    private var cameraView: JavaCameraView? = null
    private val viewModel: MainViewModel by viewModels()
    private val dataVm: DatabaseViewModel by viewModels()
    private val openCVProcessor = OpenCVProcessor()

    private val requiredFrames = 30
    private val calibSquareSize = 0.022
    private val boardSize = Size(9.0, 6.0)
    private var lastCaptureTime = 0L
    private var lastCvProcessTime = 0L
    private val cvProcessIntervalMs = 66L // ~15fps CV throttling

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!OpenCVLoader.initLocal()) {
            println("OpenCV failed to load")
        } else {
            println("OpenCV loaded successfully")
        }

        setContent {
            PainlessPrepTheme {
                AppNavHost(
                    cameraContent = { onBackClicked, roomId ->
                        LaunchedEffect(roomId) {
                            checkCameraPermission()
                            openCVProcessor.resetHistory()
                        }

                        DisposableEffect(Unit) {
                            onDispose {
                                cameraView?.disableView()
                                cameraView = null
                            }
                        }
                        CameraScreen(
                            viewModel = viewModel,
                            dataVm = dataVm,
                            roomId = roomId,
                            onBackClicked = onBackClicked,
                            onCalibrateClicked = { promptCalibration() },
                            onCaptureClicked = {
                                captureMeasurement(
                                    viewModel.info.width,
                                    viewModel.info.height
                                )
                            },
                            onInfoClicked = { showInfoCard() },
                            cameraViewFactory = { context ->
                                JavaCameraView(context, 0).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    visibility = SurfaceView.VISIBLE
                                    setCvCameraViewListener(this@MainActivity)
                                    if (ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        setCameraPermissionGranted()
                                        enableView()
                                    }
                                }.also { cameraView = it }
                            }
                        )
                    }
                )
            }
        }
    }

    /**
     * Checks whether camera permission is granted, and requests it if not.
     */
    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        if (OpenCVLoader.initLocal()) {
            cameraView?.setCameraPermissionGranted()
            cameraView?.enableView()
        }
    }

    override fun onPause() {
        super.onPause()
        cameraView?.disableView()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraView?.disableView()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            cameraView?.setCameraPermissionGranted()
            cameraView?.enableView()
        }
    }

    override fun onCameraViewStarted(width: Int, height: Int) {}
    override fun onCameraViewStopped() {}

    /**
     * Callback triggered by OpenCV [JavaCameraView] on every new camera frame.
     *
     * Depending on application state:
     * - If [MainViewModel.isCalibrating] is true: collects distinct and sharp chessboard views for calibration.
     * - If [MainViewModel.isCapturingMeasurement] is true: processes ArUco markers to measure window dimensions.
     *
     * @param inputFrame Frame wrapper providing RGBA and grayscale representations.
     * @return Processed RGBA frame to display on screen.
     */
    override fun onCameraFrame(inputFrame: CameraBridgeViewBase.CvCameraViewFrame): Mat {
        val rgba = inputFrame.rgba()
        val gray = inputFrame.gray()
        val currentTime = System.currentTimeMillis()

        val savedCalib = viewModel.savedCalibration
        val cameraMatrix = savedCalib?.cameraMatrix
        val distortionCoeffs = savedCalib?.distortionCoeffs

        if (viewModel.isCalibrating && !viewModel.isProcessingCalibration && currentTime - lastCvProcessTime >= cvProcessIntervalMs) {
            lastCvProcessTime = currentTime

            val imageSize = gray.size()
            val corners = openCVProcessor.processCalibrationFrame(gray, rgba, boardSize)

            if (corners != null) {
                // Only collect image once a second
                val enoughTimeElapsed = currentTime - lastCaptureTime > 1000

                val isDistinctFrame = enoughTimeElapsed && openCVProcessor.isDistinctCalibrationFrame(corners, viewModel.collectedImagePoints, imageSize)
                val isSharpFrame = isDistinctFrame && openCVProcessor.isSharpCalibrationFrame(gray)

                if (isSharpFrame) {
                    lastCaptureTime = currentTime

                    val objPoints = MatOfPoint3f()
                    val points = mutableListOf<Point3>()

                    for (i in 0 until boardSize.height.toInt()) {
                        for (j in 0 until boardSize.width.toInt()) {
                            points.add(
                                Point3(
                                    j * calibSquareSize,
                                    i * calibSquareSize,
                                    0.0
                                )
                            )
                        }
                    }

                    objPoints.fromList(points)

                    viewModel.collectedImagePoints.add(corners)
                    viewModel.collectedObjectPoints.add(objPoints)

                    val collectedFrames = viewModel.collectedObjectPoints.size

                    runOnUiThread {
                        Toast.makeText(
                            this,
                            "Chessboard Captured ($collectedFrames/$requiredFrames)",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    if (collectedFrames >= requiredFrames) {
                        viewModel.isCalibrating = false
                        viewModel.isProcessingCalibration = true

                        // Create independent copies for the calibration thread.
                        val objectPointsSnapshot = viewModel.collectedObjectPoints.map {
                            MatOfPoint3f(*it.toArray())
                        }

                        val imagePointsSnapshot = viewModel.collectedImagePoints.map {
                            MatOfPoint2f(*it.toArray())
                        }

                        Thread {
                            runCalibrationTask(
                                imageSize,
                                objectPointsSnapshot,
                                imagePointsSnapshot
                            )
                        }.start()
                    }
                } else {
                    // Frame not accepted
                    corners.release()
                }
            }
        } else if (viewModel.isCapturingMeasurement) {
            lastCvProcessTime = currentTime
            viewModel.info = openCVProcessor.processArucoFrame(gray, rgba, cameraMatrix, distortionCoeffs)
        }
        return rgba
    }

    /**
     * Background task to calculate camera calibration intrinsics from collected calibration frames.
     *
     * @param imageSize Resolution of calibration frames.
     * @param objectPoints List of 3D physical coordinates of chessboard corners.
     * @param imagePoints List of 2D detected image coordinates of chessboard corners.
     */
    private fun runCalibrationTask(
        imageSize: Size,
        objectPoints: List<MatOfPoint3f>,
        imagePoints: List<MatOfPoint2f>
    ) {
        val cameraMatrix = Mat.eye(3, 3, CvType.CV_64F)
        val distortionCoeffs = Mat()
        val rvecs = mutableListOf<Mat>()
        val tvecs = mutableListOf<Mat>()

        var calibrationSaved = false

        try {
            val objectPointCast = objectPoints.map { it as Mat }
            val imagePointCast = imagePoints.map { it as Mat }

            val rms = openCVProcessor.runCalibration(
                objectPointCast,
                imagePointCast,
                imageSize,
                cameraMatrix,
                distortionCoeffs,
                rvecs,
                tvecs
            )

            val isValid = openCVProcessor.isValidCalibration(
                cameraMatrix,
                distortionCoeffs,
                rms,
                imageSize
            )

            if (!isValid) {
                throw IllegalStateException("Invalid calibration result")
            }

            openCVProcessor.calculatePerViewErrors(
                objectPoints,
                imagePoints,
                cameraMatrix,
                distortionCoeffs,
                rvecs,
                tvecs
            )

            // Save calibration on the UI thread.
            runOnUiThread {
                try {
                    viewModel.saveNewCalibration(
                        cameraMatrix,
                        distortionCoeffs,
                        rms
                    )

                    Toast.makeText(
                        this,
                        "Calibration Finished! RMS ERROR: $rms",
                        Toast.LENGTH_LONG
                    ).show()

                } catch (e: Exception) {
                    cameraMatrix.release()
                    distortionCoeffs.release()
                } finally {
                    viewModel.isProcessingCalibration = false
                }
            }

            calibrationSaved = true

        } catch (e: Exception) {
            runOnUiThread {
                viewModel.isProcessingCalibration = false
                Toast.makeText(
                    this,
                    "Calibration Failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }

        } finally {
            rvecs.forEach { it.release() }
            tvecs.forEach { it.release() }

            objectPoints.forEach { it.release() }
            imagePoints.forEach { it.release() }

            if (!calibrationSaved) {
                cameraMatrix.release()
                distortionCoeffs.release()
            }
        }
    }

    /**
     * Prompts the user with instructions before beginning chessboard camera calibration.
     */
    private fun promptCalibration() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Calibration Instructions")
            .setMessage(
                "To calibrate your device, please move the camera around the provided chessboard, " +
                        "try to get many angles and different orientations of the board. " +
                        "The device will alert you when finished!"
            )
            .setPositiveButton("I understand") { _, _ ->
                viewModel.isCalibrating = true
                viewModel.collectedObjectPoints.clear()
                viewModel.collectedImagePoints.clear()
                openCVProcessor.resetHistory()
                Toast.makeText(
                    this,
                    "Beginning calibration, please keep a chessboard in camera view and move around!",
                    Toast.LENGTH_LONG
                ).show()
            }
            .setNegativeButton("Cancel") { _, _ ->
                viewModel.isCalibrating = false
                Toast.makeText(this, "Calibration ended, please retry.", Toast.LENGTH_LONG).show()
            }
        builder.create().show()
    }

    /**
     * Displays a dialog showing step-by-step instructions on how to use the app.
     */
    private fun showInfoCard() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Using The App")
            .setMessage(
                "Here is a step by step guide in using the application.\n\n" +
                        "Step 1) Calibrate your mobile camera by placing the provided chessboard in the frame...\n\n" +
                        "Step 2) Place ArUco markers in corners.\n\n" +
                        "Step 3) Position in front of window.\n\n" +
                        "Step 4) Hit Capture to save measurements.\n\n" +
                        "Step 5) Confirm room info."
            )
            .setPositiveButton("Got it!") { dialog, _ ->
                dialog.dismiss()
            }
        builder.create().show()
    }

    /**
     * Formats width and height values in 32nds of an inch and constructs a [WindowData] model.
     *
     * @param widthVal Width in inches.
     * @param heightVal Height in inches.
     * @return [WindowData] container with formatted 1/32nd-inch measurements.
     */
    private fun captureMeasurement(widthVal: Double, heightVal: Double): WindowData {
        val width32nds = openCVProcessor.decimalTo32nds(widthVal).toDoubleOrNull() ?: 0.0
        val height32nds = openCVProcessor.decimalTo32nds(heightVal).toDoubleOrNull() ?: 0.0
        return WindowData(width = width32nds, height = height32nds, paneAmount = 1)
    }
}
