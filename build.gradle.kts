// Root build configuration for morphe-patches-template

// Same Bouncy Castle security override as settings.gradle.kts, for the module configurations
// (Morphe Patcher and Android lint). Build-time only: the bundle does not ship Bouncy Castle.
allprojects {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on")) {
                useVersion("1.85")
            }
        }
    }
}
