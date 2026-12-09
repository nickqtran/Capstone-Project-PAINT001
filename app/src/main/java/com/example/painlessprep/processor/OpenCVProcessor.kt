package com.example.painlessprep.processor

import android.util.Log
import org.opencv.calib3d.Calib3d
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.DetectorParameters
import org.opencv.objdetect.Objdetect
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Container interface for processing results extracted from camera frames.
 */
interface ProcessorInfo {
    /** Formatted width string in inches and 32nds (e.g., 32 12/32"). */
    var widthString: String

    /** Formatted height string in inches and 32nds (e.g., 48 16/32"). */
    var heightString: String

    /** Geometric confidence rating (0.0 to 1.0) of the macro rectangle layout formed by ArUco markers. */
    var squareConfidence: Double

    /** Map linking each detected marker ID to its individual tracking confidence rating (0.0 to 1.0). */
    var markerConfidence: Map<Int, Double>

    /** Numeric width measurement in inches. */
    var width: Double

    /** Numeric height measurement in inches. */
    var height: Double
}

private const val MARKER_SIZE_INCHES = 2.0
private const val BORDER_SIZE_INCHES = 0.25

private const val MARKER_ASSEMBLY_SIZE_INCHES =
    MARKER_SIZE_INCHES + (BORDER_SIZE_INCHES * 2)

private const val MARKER_CENTER_OFFSET_INCHES =
    MARKER_ASSEMBLY_SIZE_INCHES / 2.0

/**
 * OpenCV computer vision processor handling camera calibration and ArUco marker pose estimation.
 *
 * Provides functionality for:
 * 1. Camera calibration using chessboard pattern detection and parameter estimation.
 * 2. Real-time ArUco marker detection, sub-pixel corner refinement, and 3D pose estimation ([Calib3d.solvePnP]).
 * 3. Spatial geometry verification and marker tracking confidence evaluation.
 */
class OpenCVProcessor {

    private val dictionary by lazy { Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50) }
    private val parameters by lazy {
        DetectorParameters().apply {
            set_cornerRefinementMethod(Objdetect.CORNER_REFINE_SUBPIX)
            set_cornerRefinementWinSize(5)
            set_cornerRefinementMaxIterations(50)
            set_cornerRefinementMinAccuracy(0.001)
        }
    }
    private val arucoDetector by lazy { ArucoDetector(dictionary, parameters) }

    private val WARN_SCALAR = Scalar(255.0, 255.0, 0.0)
    private val GOOD_SCALAR = Scalar(0.0, 255.0, 0.0)

    private val widthHistory = ArrayDeque<Double>()
    private val heightHistory = ArrayDeque<Double>()
    private val maxHistorySize = 15

    /**
     * Resets the window history buffer for width and height measurements.
     */
    fun resetHistory() {
        widthHistory.clear()
        heightHistory.clear()
    }

    /**
     * Computes the median value of a list of measurements to filter out transient tracking noise.
     *
     * @param history List of recent numerical values.
     * @return The median value, or 0.0 if the history is empty.
     */
    private fun computeFilteredValue(history: List<Double>): Double {
        if (history.isEmpty()) return 0.0
        val sorted = history.sorted()
        val size = sorted.size
        return if (size % 2 == 1) {
            sorted[size / 2]
        } else {
            (sorted[size / 2 - 1] + sorted[size / 2]) / 2.0
        }
    }

    /**
     * Evaluates image sharpness using the variance of the Laplacian operator to reject blurry calibration frames.
     *
     * @param gray Grayscale camera image [Mat].
     * @param minSharpness Minimum variance threshold required for acceptance.
     * @return True if the image sharpness meets or exceeds [minSharpness].
     */
    fun isSharpCalibrationFrame(
        gray: Mat,
        minSharpness: Double = 100.0
    ): Boolean {
        val laplacian = Mat()
        val mean = MatOfDouble()
        val stdDev = MatOfDouble()

        try {
            Imgproc.Laplacian(
                gray,
                laplacian,
                CvType.CV_64F
            )

            Core.meanStdDev(
                laplacian,
                mean,
                stdDev
            )

            val standardDeviation = stdDev.toArray()[0]
            val sharpness = standardDeviation * standardDeviation

            Log.d("Calibration", "Frame sharpness: $sharpness")
            return sharpness >= minSharpness

        } finally {
            laplacian.release()
            mean.release()
            stdDev.release()
        }
    }

    /**
     * Validates camera calibration matrices to ensure parameters fall within physically realistic bounds.
     *
     * @param cameraMatrix Computed 3x3 camera matrix.
     * @param distortionCoeffs Distortion coefficients matrix.
     * @param rms Root Mean Square reprojection error.
     * @param imageSize Dimensions of the calibration image frame.
     * @return True if the calibration parameters are valid and non-degenerate.
     */
    fun isValidCalibration(
        cameraMatrix: Mat,
        distortionCoeffs: Mat,
        rms: Double,
        imageSize: Size
    ): Boolean {
        if (!rms.isFinite() || rms < 0.0) {
            return false
        }

        if (cameraMatrix.rows() != 3 || cameraMatrix.cols() != 3) {
            return false
        }

        if (distortionCoeffs.empty()) {
            return false
        }

        if (!Core.checkRange(cameraMatrix) || !Core.checkRange(distortionCoeffs)) {
            return false
        }

        val fx = cameraMatrix.get(0, 0)[0]
        val fy = cameraMatrix.get(1, 1)[0]
        val cx = cameraMatrix.get(0, 2)[0]
        val cy = cameraMatrix.get(1, 2)[0]

        return fx > 0.0 &&
                fy > 0.0 &&
                cx >= 0.0 &&
                cx <= imageSize.width &&
                cy >= 0.0 &&
                cy <= imageSize.height
    }

    /**
     * Checks if a calibration frame is sufficiently distinct from previously collected frames
     * to prevent redundant poses from skewing the calibration.
     *
     * @param corners Detected chessboard corners for the current frame.
     * @param previousFrames List of corner arrays from previously collected frames.
     * @param imageSize Frame dimensions.
     * @param minDifferenceRatio Minimum ratio of frame diagonal required for spatial distinction.
     * @return True if the current frame provides a new camera pose perspective.
     */
    fun isDistinctCalibrationFrame(
        corners: MatOfPoint2f,
        previousFrames: List<MatOfPoint2f>,
        imageSize: Size,
        minDifferenceRatio: Double = 0.03
    ): Boolean {
        if (previousFrames.isEmpty()) {
            return true
        }

        val currentPoints = corners.toArray()
        val imageDiagonal = hypot(imageSize.width, imageSize.height)
        val minDifference = imageDiagonal * minDifferenceRatio

        for (previousFrame in previousFrames) {
            val previousPoints = previousFrame.toArray()

            if (currentPoints.size != previousPoints.size) {
                continue
            }

            var totalDistance = 0.0
            var reversedDistance = 0.0

            for (i in currentPoints.indices) {
                totalDistance += hypot(
                    currentPoints[i].x - previousPoints[i].x,
                    currentPoints[i].y - previousPoints[i].y
                )

                val reversedPoint = previousPoints[previousPoints.lastIndex - i]
                reversedDistance += hypot(
                    currentPoints[i].x - reversedPoint.x,
                    currentPoints[i].y - reversedPoint.y
                )
            }

            val averageDistance = minOf(totalDistance, reversedDistance) / currentPoints.size

            if (averageDistance < minDifference) {
                return false
            }
        }

        return true
    }

    /**
     * Calculates the per-view reprojection error across all captured calibration views.
     *
     * @param objectPoints List of 3D chessboard corner coordinates.
     * @param imagePoints List of detected 2D corner image coordinates.
     * @param cameraMatrix Camera intrinsic matrix.
     * @param distortionCoeffs Camera distortion coefficients.
     * @param rvecs Rotation vectors per view.
     * @param tvecs Translation vectors per view.
     * @return List of RMS reprojection errors for each calibration view.
     */
    fun calculatePerViewErrors(
        objectPoints: List<MatOfPoint3f>,
        imagePoints: List<MatOfPoint2f>,
        cameraMatrix: Mat,
        distortionCoeffs: Mat,
        rvecs: List<Mat>,
        tvecs: List<Mat>
    ): List<Double> {
        val errors = mutableListOf<Double>()
        val distCoeffs = MatOfDouble(distortionCoeffs)

        try {
            for (i in objectPoints.indices) {
                val projectedPoints = MatOfPoint2f()

                try {
                    Calib3d.projectPoints(
                        objectPoints[i],
                        rvecs[i],
                        tvecs[i],
                        cameraMatrix,
                        distCoeffs,
                        projectedPoints
                    )

                    val error = Core.norm(
                        imagePoints[i],
                        projectedPoints,
                        Core.NORM_L2
                    )

                    val pointCount = objectPoints[i].total().toDouble()
                    val rms = error / sqrt(pointCount)

                    errors.add(rms)

                } finally {
                    projectedPoints.release()
                }
            }

            return errors

        } finally {
            distCoeffs.release()
        }
    }

    /**
     * Runs camera calibration using collected 3D object points and 2D image points.
     *
     * @param objectPointCast List of 3D object points [Mat].
     * @param imagePointCast List of 2D image points [Mat].
     * @param imageSize Dimensions of the camera frame.
     * @param cameraMatrix Output matrix for camera intrinsics.
     * @param distortionCoeffs Output matrix for distortion coefficients.
     * @param rvecs Output list for rotation vectors per view.
     * @param tvecs Output list for translation vectors per view.
     * @return Overall Root Mean Square (RMS) reprojection error in pixels.
     */
    fun runCalibration(
        objectPointCast: List<Mat>,
        imagePointCast: List<Mat>,
        imageSize: Size,
        cameraMatrix: Mat,
        distortionCoeffs: Mat,
        rvecs: MutableList<Mat>,
        tvecs: MutableList<Mat>
    ): Double {
        val flags = 0
        val criteria = TermCriteria(
            TermCriteria.EPS or TermCriteria.MAX_ITER,
            100,
            1e-9
        )

        return Calib3d.calibrateCamera(
            objectPointCast,
            imagePointCast,
            imageSize,
            cameraMatrix,
            distortionCoeffs,
            rvecs,
            tvecs,
            flags,
            criteria
        )
    }

    /**
     * Processes a single camera frame during calibration, detecting chessboard corners if present.
     *
     * @param gray Grayscale camera frame.
     * @param rgba Color camera frame for drawing corner overlays.
     * @param boardSize Inner corner dimensions of the chessboard (e.g., 9x6).
     * @return Detected 2D corner points if the chessboard was found, or null otherwise.
     */
    fun processCalibrationFrame(
        gray: Mat,
        rgba: Mat,
        boardSize: Size,
    ): MatOfPoint2f? {
        val corners = MatOfPoint2f()

        val flags = Calib3d.CALIB_CB_NORMALIZE_IMAGE or
                Calib3d.CALIB_CB_EXHAUSTIVE or
                Calib3d.CALIB_CB_ACCURACY

        val foundBoard = Calib3d.findChessboardCornersSB(
            gray,
            boardSize,
            corners,
            flags
        )

        if (!foundBoard) {
            corners.release()
            return null
        }

        Calib3d.drawChessboardCorners(
            rgba,
            boardSize,
            corners,
            true
        )

        return corners
    }

    /**
     * Calculates a tracking confidence rating for a rectangular framework formed by 3 ArUco markers.
     * Automatically identifies the layout orientation and verifies orthogonality and perspective constraints.
     *
     * @param corners List of detected ArUco marker corners.
     * @param ids Mat containing detected marker IDs.
     * @return Structural confidence rating between 0.0 (invalid/collinear) and 1.0 (perfect right-angle layout).
     */
    fun evaluateDynamicRectangleConfidence(
        corners: List<Mat>,
        ids: Mat
    ): Double {
        // Basic verification: We need exactly 3 markers to perform the verification
        if (ids.empty() || corners.isEmpty() || ids.rows() < 3) return 0.0

        // 1. Extract 2D pixel coordinates using primitives to avoid any matrix pointer traps
        val centers = ArrayList<Point>()
        val totalDetected = min(ids.rows(), corners.size)

        for (i in 0 until totalDetected) {
            val cornerMat = corners[i]

            val d0 = cornerMat.get(0, 0) ?: continue
            val d1 = cornerMat.get(0, 1) ?: continue
            val d2 = cornerMat.get(0, 2) ?: continue
            val d3 = cornerMat.get(0, 3) ?: continue

            val cx = (d0[0] + d1[0] + d2[0] + d3[0]) / 4.0
            val cy = (d0[1] + d1[1] + d2[1] + d3[1]) / 4.0
            centers.add(Point(cx, cy))
        }

        if (centers.size < 3) return 0.0

        val pA = centers[0]
        val pB = centers[1]
        val pC = centers[2]

        // 2. Identify the corner vertex using the longest side (the diagonal hypotenuse)
        val distAB = sqrt((pB.x - pA.x).pow(2) + (pB.y - pA.y).pow(2))
        val distBC = sqrt((pC.x - pB.x).pow(2) + (pC.y - pB.y).pow(2))
        val distCA = sqrt((pA.x - pC.x).pow(2) + (pA.y - pC.y).pow(2))
        val maxDist = max(distAB, max(distBC, distCA))

        val cornerPoint: Point
        val endPoint1: Point
        val endPoint2: Point

        when (maxDist) {
            distBC -> { cornerPoint = pA; endPoint1 = pB; endPoint2 = pC }
            distCA -> { cornerPoint = pB; endPoint1 = pA; endPoint2 = pC }
            else   -> { cornerPoint = pC; endPoint1 = pA; endPoint2 = pB }
        }

        // In any perspective projection of a rectangle, the internal angle
        // formed at the corner vertex must satisfy the projection
        // constraint with the remaining layout vertices.
        val side1Sq = (endPoint1.x - cornerPoint.x).pow(2) + (endPoint1.y - cornerPoint.y).pow(2)
        val side2Sq = (endPoint2.x - cornerPoint.x).pow(2) + (endPoint2.y - cornerPoint.y).pow(2)
        val diagSq = (endPoint1.x - endPoint2.x).pow(2) + (endPoint1.y - endPoint2.y).pow(2)

        // Calculate how close the triangle is to a right-angled intersection (a² + b² = c²)
        val expectedDiagSq = side1Sq + side2Sq

        // If the points are placed in a random triangle layout, the variance between
        // expected and actual diagonal lengths blows up instantly.
        val varianceRatio = min(expectedDiagSq, diagSq) / max(expectedDiagSq, diagSq)

        // Ensure markers aren't all on single line
        val area = abs(cornerPoint.x * (endPoint1.y - endPoint2.y) + endPoint1.x * (endPoint2.y - cornerPoint.y) + endPoint2.x * (cornerPoint.y - endPoint1.y)) / 2.0
        val minRequiredArea = maxDist.pow(2) * 0.05 // Triangle must have a meaningful interior volume

        if (area < minRequiredArea) return 0.0

        // smooth out confidence
        val confidence = max(0.0, (varianceRatio - 0.5) * 2.0)
        return Math.round(confidence * 100.0) / 100.0
    }

    /**
     * Calculates a tracking confidence score for individual detected ArUco markers based on reprojection error and squareness symmetry.
     *
     * @param corners List of detected marker corners.
     * @param ids Mat containing detected marker IDs.
     * @param rvecs Rotation vectors per marker.
     * @param tvecs Translation vectors per marker.
     * @param cameraMatrix Camera intrinsic matrix.
     * @param distCoeffs Camera distortion coefficients.
     * @param markerLength Physical length of the marker side in meters.
     * @return Map linking Marker ID to confidence score (0.0 to 1.0).
     */
    fun calculateConfidence(
        corners: List<Mat>,
        ids: Mat,
        rvecs: List<Pair<Int, Mat>>,
        tvecs: List<Pair<Int, Mat>>,
        cameraMatrix: Mat,
        distCoeffs: MatOfDouble,
        markerLength: Double = 0.0508
    ): Map<Int, Double> {
        val confidenceScores = HashMap<Int, Double>()
        if (ids.empty() || corners.isEmpty()) return confidenceScores

        val halfLength = markerLength / 2.0
        val objPointsMat = MatOfPoint3f(
            Point3(-halfLength, halfLength, 0.0),
            Point3(halfLength, halfLength, 0.0),
            Point3(halfLength, -halfLength, 0.0),
            Point3(-halfLength, -halfLength, 0.0)
        )

        val rvecMap = rvecs.toMap()
        val tvecMap = tvecs.toMap()

        val totalMarkers = ids.rows()
        for (i in 0 until totalMarkers) {
            val markerId = ids.get(i, 0)[0].toInt()

            val rvec = rvecMap[markerId] ?: continue
            val tvec = tvecMap[markerId] ?: continue

            val markerCornersMat = MatOfPoint2f()
            corners[i].convertTo(markerCornersMat, CvType.CV_32F)
            val cornerPoints = markerCornersMat.toArray()

            val projectedPointsMat = MatOfPoint2f()
            Calib3d.projectPoints(objPointsMat, rvec, tvec, cameraMatrix, distCoeffs, projectedPointsMat)
            val projectedPoints = projectedPointsMat.toArray()

            var totalReprojError = 0.0
            for (j in 0..3) {
                val dist = Core.norm(MatOfPoint2f(cornerPoints[j]), MatOfPoint2f(projectedPoints[j]))
                totalReprojError += dist
            }
            val meanReprojError = totalReprojError / 4.0

            val sides = DoubleArray(4)
            sides[0] = Core.norm(MatOfPoint2f(cornerPoints[0]), MatOfPoint2f(cornerPoints[1]))
            sides[1] = Core.norm(MatOfPoint2f(cornerPoints[1]), MatOfPoint2f(cornerPoints[2]))
            sides[2] = Core.norm(MatOfPoint2f(cornerPoints[2]), MatOfPoint2f(cornerPoints[3]))
            sides[3] = Core.norm(MatOfPoint2f(cornerPoints[3]), MatOfPoint2f(cornerPoints[0]))

            val avgSideLength = sides.average()
            val sideVariance = sides.map { (it - avgSideLength).pow(2) }.average()

            val geomScore = max(0.0, 1.0 - (sideVariance / avgSideLength.pow(2)))
            val reprojScore = max(0.0, 1.0 - (meanReprojError / 5.0))

            val finalConfidence = (geomScore * 0.4) + (reprojScore * 0.6)
            confidenceScores[markerId] = Math.round(finalConfidence * 100.0) / 100.0

            markerCornersMat.release()
            projectedPointsMat.release()
        }

        objPointsMat.release()
        return confidenceScores
    }

    /**
     * Processes a single camera frame for ArUco marker detection, pose estimation, and window measurement calculation.
     *
     * @param gray Grayscale image frame.
     * @param rgba Color image frame for drawing marker boundary polygons and text overlays.
     * @param cameraMatrix Camera intrinsic matrix (null if uncalibrated).
     * @param distortionCoeffs Camera distortion coefficients (null if uncalibrated).
     * @return [ProcessorInfo] object containing measured dimensions, formatted strings, and confidence scores.
     */
    fun processArucoFrame(
        gray: Mat,
        rgba: Mat,
        cameraMatrix: Mat?,
        distortionCoeffs: Mat?
    ): ProcessorInfo {
        val corners = ArrayList<Mat>()
        val ids = Mat()
        arucoDetector.detectMarkers(gray, corners, ids)

        val squareConfidences = evaluateDynamicRectangleConfidence(corners, ids)
        val rectangeConfidence = GeometryUtils.diagnoseRectangleLayout(corners, ids)
        var markerConfidences = emptyMap<Int, Double>()
        var formatWidth = ""
        var formatHeight = ""

        var width = 0.0
        var height = 0.0
        val markerTvecs = mutableListOf<Pair<Int, Mat>>()
        val markerRvecs = mutableListOf<Pair<Int, Mat>>()

        if (!ids.empty() && cameraMatrix != null && distortionCoeffs != null) {

            val coefficientCount =
                (distortionCoeffs.total() * distortionCoeffs.channels()).toInt()

            val distArray = DoubleArray(coefficientCount)
            val coefficientMatrix = distortionCoeffs.reshape(1, 1)
            coefficientMatrix.get(0, 0, distArray)

            val dCoeffMatOfDouble = MatOfDouble()
            dCoeffMatOfDouble.fromArray(*distArray)

            for (i in corners.indices) {
                val corner = corners[i]
                // grab our marker id
                val markerId = ids[i, 0][0].toInt()

                // create our imagePoitns matrix, just uses the corners array values
                val pts = corner.reshape(2, 4)
                val imagePoints = MatOfPoint2f(pts)

                //Now we need to define our known marker sizes for proper estimation
                //2inch = 0.05
                //2.5inch = 0.064
                //3inch = 0.076
                val markerSize = 0.0508

                //now for our objectPoints matrix, this contains the markers coordinates to be changed

                val halfSize = markerSize / 2.0

                val objectPoints = MatOfPoint3f(
                    Point3(-halfSize, halfSize, 0.0),
                    Point3(halfSize, halfSize, 0.0),
                    Point3(halfSize, -halfSize, 0.0),
                    Point3(-halfSize, -halfSize, 0.0)
                )

                // run SolvePNP to compute our rvec and tvec using IPPE_SQUARE for high precision
                val rvec = Mat()
                val tvec = Mat()
                val success = Calib3d.solvePnP(
                    objectPoints,
                    imagePoints,
                    cameraMatrix,
                    dCoeffMatOfDouble,
                    rvec,
                    tvec,
                    false,
                    Calib3d.SOLVEPNP_IPPE_SQUARE
                )

                if (!success || rvec.empty() || tvec.empty() || !Core.checkRange(rvec) || !Core.checkRange(tvec) || tvec.get(2, 0)[0] <= 0.0) {
                    rvec.release()
                    tvec.release()
                    continue
                }

                markerTvecs.add(Pair(markerId, tvec))
                markerRvecs.add(Pair(markerId, rvec))

                val points = MatOfPoint(
                    Point(corner.get(0, 0)[0], corner.get(0, 0)[1]),
                    Point(corner.get(0, 1)[0], corner.get(0, 1)[1]),
                    Point(corner.get(0, 2)[0], corner.get(0, 2)[1]),
                    Point(corner.get(0, 3)[0], corner.get(0, 3)[1])
                )
                val thickness = 4

                var outlineColor = GOOD_SCALAR
                if (i == rectangeConfidence.culpritMarkerIndex) {
                    outlineColor = WARN_SCALAR
                }

                Imgproc.polylines(rgba, listOf(points), true, outlineColor, thickness)
            }

            markerConfidences = calculateConfidence(corners, ids, markerRvecs, markerTvecs, cameraMatrix, dCoeffMatOfDouble, 0.05)

            var lineIndex = 0
            for (i in 0 until markerTvecs.size) {
                for (j in i + 1 until markerTvecs.size) {
                    val (id1, tvec1) = markerTvecs[i]
                    val (id2, tvec2) = markerTvecs[j]

                    if ((id1 == 0 && id2 == 2) || (id1 == 2 && id2 == 0)) continue

                    val dx = tvec2.get(0, 0)[0] - tvec1.get(0, 0)[0]
                    val dy = tvec2.get(1, 0)[0] - tvec1.get(1, 0)[0]
                    val dz = tvec2.get(2, 0)[0] - tvec1.get(2, 0)[0]

                    val distanceMeters = sqrt(dx * dx + dy * dy + dz * dz)
                    val rawDistance = (distanceMeters * 39.37007874) + MARKER_ASSEMBLY_SIZE_INCHES

                    if ((id1 == 0 && id2 == 1) || (id1 == 1 && id2 == 0)) {
                        height = rawDistance
                        formatHeight = decimalTo32nds(height)
                    } else if ((id1 == 1 && id2 == 2) || (id1 == 2 && id2 == 1)) {
                        width = rawDistance
                        formatWidth = decimalTo32nds(width)
                    }
                    lineIndex++
                }
            }
        }

        if (width > 0.0 && height > 0.0 &&
            markerTvecs.size == 3 &&
            markerConfidences.values.all { it >= 0.8 }) {

            widthHistory.addLast(width)
            heightHistory.addLast(height)

            while (widthHistory.size > maxHistorySize) {
                widthHistory.removeFirst()
            }

            while (heightHistory.size > maxHistorySize) {
                heightHistory.removeFirst()
            }
        }

        val filteredWidth = if (widthHistory.isNotEmpty()) computeFilteredValue(widthHistory) else width
        val filteredHeight = if (heightHistory.isNotEmpty()) computeFilteredValue(heightHistory) else height

        val formattedAvgWidth = if (filteredWidth > 0.0) decimalTo32nds(filteredWidth) else formatWidth
        val formattedAvgHeight = if (filteredHeight > 0.0) decimalTo32nds(filteredHeight) else formatHeight

        if (filteredHeight > 0.0) {
            Imgproc.putText(
                rgba,
                "Height: ${decimalTo32nds(filteredHeight)}",
                Point(50.0, 50.0),
                Imgproc.FONT_HERSHEY_SIMPLEX,
                0.8,
                Scalar(5.0, 252.0, 244.0),
                2
            )
        }
        if (filteredWidth > 0.0) {
            Imgproc.putText(
                rgba,
                "Width: ${decimalTo32nds(filteredWidth)}",
                Point(50.0, 80.0),
                Imgproc.FONT_HERSHEY_SIMPLEX,
                0.8,
                Scalar(5.0, 252.0, 244.0),
                2
            )
        }

        val captureInfo: ProcessorInfo = object : ProcessorInfo {
            override var widthString: String = formattedAvgWidth
            override var heightString: String = formattedAvgHeight
            override var squareConfidence: Double = squareConfidences
            override var markerConfidence: Map<Int, Double> = markerConfidences
            override var width: Double = filteredWidth
            override var height: Double = filteredHeight
        }
        return captureInfo
    }

    /**
     * Converts a measurement in decimal inches into a user-friendly string formatted in whole inches and 32nds.
     *
     * @param inches Numerical measurement in inches.
     * @return Formatted string (e.g., 24 16/32" or 24").
     */
    fun decimalTo32nds(inches: Double): String {
        val wholeInches = inches.toInt()
        val remainder = inches - wholeInches
        val thirtySeconds = (remainder * 32).roundToInt()

        return when (thirtySeconds) {
            0 -> "$wholeInches\""
            32 -> "${wholeInches + 1}\""
            else -> "$wholeInches $thirtySeconds/32\""
        }
    }
}
