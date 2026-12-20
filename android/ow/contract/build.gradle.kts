plugins {
    id("opencode.android.library")
}

android {
    namespace = "io.github.hastagaming.openw.contract"
}

dependencies {
    api(libs.kotlinx.coroutines.core)
}
