package com.farrelad.dekko.ml

import androidx.annotation.StringRes
import com.farrelad.dekko.R

enum class DermaModel(
    val id: String,
    val displayName: String,
    val shortName: String,
    val assetPath: String,
    val sizeMb: Double,
    val pcCpuMs: Double,
    val testSensitivityPct: Double,
    val testRocAuc: Double,
) {
    MOBILENET_V3_SMALL(
        id = "mobilenet_v3_small",
        displayName = "MobileNetV3-Small",
        shortName = "V3-Small",
        assetPath = "models/mobilenet_v3_small_xai.onnx",
        sizeMb = 3.55,
        pcCpuMs = 1.40,
        testSensitivityPct = 81.06,
        testRocAuc = 0.835,
    ),
    MOBILENET_V3_LARGE(
        id = "mobilenet_v3_large",
        displayName = "MobileNetV3-Large",
        shortName = "V3-Large",
        assetPath = "models/mobilenet_v3_large_xai.onnx",
        sizeMb = 11.33,
        pcCpuMs = 3.05,
        testSensitivityPct = 84.68,
        testRocAuc = 0.866,
    ),
    MOBILENET_V2(
        id = "mobilenet_v2",
        displayName = "MobileNetV2 (Baseline)",
        shortName = "V2-Base",
        assetPath = "models/mobilenet_v2_xai.onnx",
        sizeMb = 8.47,
        pcCpuMs = 2.37,
        testSensitivityPct = 80.85,
        testRocAuc = 0.859,
    ),
}

data class SampleImage(
    @StringRes val nameRes: Int,
    val label: String,
    @StringRes val labelRes: Int,
    val assetPath: String,
)

@StringRes
fun groundTruthLabelRes(label: String): Int =
    if (label.equals("Malignant", ignoreCase = true)) {
        R.string.label_malignant
    } else {
        R.string.label_benign
    }

val BUNDLED_SAMPLES =
    listOf(
        SampleImage(
            nameRes = R.string.sample_malignant_1,
            label = "Malignant",
            labelRes = R.string.label_malignant,
            assetPath = "samples/malignant_1.jpg",
        ),
        SampleImage(
            nameRes = R.string.sample_malignant_2,
            label = "Malignant",
            labelRes = R.string.label_malignant,
            assetPath = "samples/malignant_2.jpg",
        ),
        SampleImage(
            nameRes = R.string.sample_benign_1,
            label = "Benign",
            labelRes = R.string.label_benign,
            assetPath = "samples/benign_1.jpg",
        ),
        SampleImage(
            nameRes = R.string.sample_benign_2,
            label = "Benign",
            labelRes = R.string.label_benign,
            assetPath = "samples/benign_2.jpg",
        ),
    )
