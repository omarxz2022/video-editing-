// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

// Ensure debug.keystore exists on fresh GitHub clones without modifying tracked keystore files.
run {
  val debugKeystoreFile = rootProject.file("debug.keystore")
  val debugKeystoreBase64 = rootProject.file("debug.keystore.base64")
  if (!debugKeystoreFile.exists() && debugKeystoreBase64.exists()) {
    val encoded = debugKeystoreBase64.readText().replace("\\s".toRegex(), "")
    debugKeystoreFile.writeBytes(java.util.Base64.getDecoder().decode(encoded))
  }
}
