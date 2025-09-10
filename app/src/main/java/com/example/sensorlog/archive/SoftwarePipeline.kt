/*
 * Copyright 2022 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License")
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.archive

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CaptureRequest
import android.util.Log
import android.util.Range
import android.view.Surface
import com.example.android.camera.utils.AutoFitSurfaceView

class SoftwarePipeline(width: Int, height: Int, fps: Int, filterOn: Boolean,
                       characteristics: CameraCharacteristics, encoder: EncoderWrapper,
                       viewFinder: AutoFitSurfaceView) : Pipeline(width, height, fps, filterOn,
                characteristics, encoder, viewFinder) {

    override fun createPreviewRequest(session: CameraCaptureSession): CaptureRequest? {
        // Capture request holds references to target surfaces
        return session.device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
            // Add the preview surface target
            addTarget(viewFinder.holder.surface)

//            if (previewStabilization) {
//                set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
//                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION)
//            }
        }.build()
    }

    override fun createRecordRequest(session: CameraCaptureSession,
            useOIS: Boolean,
            focusDist: Float): CaptureRequest {
        // Capture request holds references to target surfaces
        return session.device.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
            // Add the preview and recording surface targets
            addTarget(viewFinder.holder.surface)
            addTarget(encoder.getInputSurface())

            // Sets user requested FPS for all targets
            set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(fps, fps))

//            val available_eis = characteristics.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
//            val available_ois = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
//            var eis_str = ""
//            var ois_str = ""
//            if (available_eis != null) {
//                for(aeis in available_eis){
//                    eis_str = "$eis_str $aeis"
//                }
//            }
//            if(available_ois != null){
//                for(aois in available_ois){
//                    ois_str = "$ois_str $aois"
//                }
//            }
//            Log.d("CAP_MODE","Available EIS:$eis_str OIS:$ois_str")
            val calibrated = characteristics.get(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)
            Log.d("CAP_MODE","FD calibrated:$calibrated")

            if(focusDist >= 0.0f) {
                set(CaptureRequest.CONTROL_AF_MODE,0) //0:Off 1:Auto 2:Macro 3:Continuous Video
                set(CaptureRequest.LENS_FOCUS_DISTANCE, focusDist)
            } else {
                set(CaptureRequest.CONTROL_AF_MODE,1)
            }

//            val default_ois = get(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE)
//            val default_eis = get(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE)
//            Log.d("CAP_MODE","default OIS:$default_ois EIS:$default_eis")

            if(useOIS){
                set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON)
            } else {
                set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF)
            }

//            val af_mode = get(CaptureRequest.CONTROL_AF_MODE)
//            val focus_dist = get(CaptureRequest.LENS_FOCUS_DISTANCE)
//            val use_ois = get(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE)
//            val use_eis = get(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE)
//            Log.d("CAP_MODE","AF:$af_mode FD:$focus_dist OIS:$use_ois EIS:$use_eis")

//            if (previewStabilization) {
//                set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
//                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION)
//            }
        }.build()
    }

    override fun getTargets(): List<Surface> {
        return listOf(viewFinder.holder.surface, encoder.getInputSurface())
    }
}