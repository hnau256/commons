plugins {
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

dependencies {
    api(project(":kotlin"))
    implementation(hnau.ksp.api)
    implementation(hnau.kotlinpoet.core)
}
