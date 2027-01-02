plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}

// Versión de la app
val appVersionName by extra("0.13.1")
val appVersionCode by extra(21)

tasks.register("printVersionName") {
    val v = appVersionName
    doLast { println(v) }
}
