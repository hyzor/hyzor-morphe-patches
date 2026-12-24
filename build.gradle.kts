// Root build configuration for morphe-patches-template

// Same security overrides as settings.gradle.kts, for the module configurations (Morphe Patcher and
// Android lint). jose4j and JDOM are only on the plugin classpath. Build-time only: the bundle
// ships none of these.
allprojects {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on")) {
                useVersion("1.85")
            }
            if (requested.group == "com.google.guava" && requested.name == "guava") {
                useVersion("33.7.2-jre")
            }
        }
    }
}
