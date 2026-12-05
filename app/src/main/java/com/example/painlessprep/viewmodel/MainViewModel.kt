package com.example.painlessprep.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.painlessprep.model.CalibrationData
import com.example.painlessprep.model.WindowData
import com.example.painlessprep.data.CalibrationRepository
import com.example.painlessprep.data.MeasurementRepository
import com.example.painlessprep.processor.ProcessorInfo
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.MatOfPoint3f

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val calibrationRepo = CalibrationRepository(application)
    private val measurementRepo = MeasurementRepository(application)

    @Volatile
    var isCalibrating = false
    @Volatile
    var isProcessingCalibration = false

    var isCapturingMeasurement = true

    var info: ProcessorInfo = object : ProcessorInfo {
        override var widthString: String = ""
        override var heightString: String = ""
        override var squareConfidence: Double = 0.0
        override var markerConfidence: Map<Int, Double> = emptyMap()
        override var width: Double = 0.0
        override var height: Double = 0.0
    }

    val collectedImagePoints = mutableListOf<MatOfPoint2f>()
    val collectedObjectPoints = mutableListOf<MatOfPoint3f>()

    // Private set prevents setting this var outside of this class.
    var savedCalibration: CalibrationData? = calibrationRepo.loadCalibration()
        private set

    private val _rmsDisplay = MutableLiveData<Double>()
    val rmsDisplay: LiveData<Double> = _rmsDisplay

    init {
        savedCalibration?.let { _rmsDisplay.postValue(it.rms) }
    }

    fun saveNewCalibration(cameraMatrix: Mat, distortionCoeffs: Mat, rms: Double) {
        calibrationRepo.saveCalibration(cameraMatrix, distortionCoeffs, rms)
        savedCalibration = CalibrationData(cameraMatrix, distortionCoeffs, rms)
        _rmsDisplay.postValue(rms)
    }

    fun saveMeasurement(windowData: WindowData) {
        measurementRepo.saveMeasurement(windowData)
    }
}
