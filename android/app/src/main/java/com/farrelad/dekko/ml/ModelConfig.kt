package com.farrelad.dekko.ml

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
    val name: String,
    val label: String,
    val assetPath: String,
)

val BUNDLED_SAMPLES =
    listOf(
        SampleImage("Malignant 1", "Malignant", "samples/malignant_1.jpg"),
        SampleImage("Malignant 2", "Malignant", "samples/malignant_2.jpg"),
        SampleImage("Benign 1", "Benign", "samples/benign_1.jpg"),
        SampleImage("Benign 2", "Benign", "samples/benign_2.jpg"),
    )
