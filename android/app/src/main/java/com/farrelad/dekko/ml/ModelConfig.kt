package com.farrelad.dekko.ml

import androidx.annotation.StringRes
import com.farrelad.dekko.R

enum class DermaModel(
    val id: String,
    val displayName: String,
    val shortName: String,
    val fileName: String,
    val sha256: String,
    val sizeMb: Double,
    val pcCpuMs: Double,
    val testSensitivityPct: Double,
    val testRocAuc: Double,
) {
    MOBILENET_V3_SMALL(
        id = "mobilenet_v3_small",
        displayName = "MobileNetV3-Small",
        shortName = "V3-Small",
        fileName = "mobilenet_v3_small_xai.onnx",
        sha256 = "eded719cb404c9ca8a411d6bb86e7c763e5d960dd22a046c348880bd95275051",
        sizeMb = 3.55,
        pcCpuMs = 1.40,
        testSensitivityPct = 81.06,
        testRocAuc = 0.835,
    ),
    MOBILENET_V3_LARGE(
        id = "mobilenet_v3_large",
        displayName = "MobileNetV3-Large",
        shortName = "V3-Large",
        fileName = "mobilenet_v3_large_xai.onnx",
        sha256 = "0b9bf009a8be161af5ddd2ba27c3e3e73c3b217b7d1d82b29895602b0e613601",
        sizeMb = 11.33,
        pcCpuMs = 3.05,
        testSensitivityPct = 84.68,
        testRocAuc = 0.866,
    ),
    MOBILENET_V2(
        id = "mobilenet_v2",
        displayName = "MobileNetV2 (Baseline)",
        shortName = "V2-Base",
        fileName = "mobilenet_v2_xai.onnx",
        sha256 = "d05f989bb2169cb7aac50e299eb849dadde35e0281b27dff7775b9c2fd9796cf",
        sizeMb = 8.47,
        pcCpuMs = 2.37,
        testSensitivityPct = 80.85,
        testRocAuc = 0.859,
    ),

    /** A user-imported .onnx. Never verified; metrics are unknown. */
    CUSTOM(
        id = "custom_imported",
        displayName = "Imported model",
        shortName = "Imported",
        fileName = "custom_imported.onnx",
        sha256 = "",
        sizeMb = 0.0,
        pcCpuMs = 0.0,
        testSensitivityPct = 0.0,
        testRocAuc = 0.0,
    ),
    ;

    val isCustom: Boolean get() = this == CUSTOM

    /** Official models are downloadable from the model release and verified by SHA-256. */
    val downloadUrl: String? get() = if (isCustom) null else "$MODEL_RELEASE_BASE_URL/$fileName"

    companion object {
        const val MODEL_RELEASE_BASE_URL =
            "https://github.com/FarrelAD/dekko-mobilenetv3-xai/releases/download/models-v1"

        val official: List<DermaModel> = entries.filter { !it.isCustom }
    }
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
