plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}

// Versión de la app
val appVersionName by extra("0.1.2")
val appVersionCode by extra(3)

tasks.register("printVersionName") {
    val v = appVersionName
    doLast { println(v) }
}
