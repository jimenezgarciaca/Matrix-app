plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}

// Versión de la app
val appVersionName by extra("0.13.0")
val appVersionCode by extra(20)

tasks.register("printVersionName") {
    val v = appVersionName
    doLast { println(v) }
}
