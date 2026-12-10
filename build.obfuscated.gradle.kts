plugins {
    id("net.fabricmc.fabric-loom-remap")
    id("me.modmuss50.mod-publish-plugin")
}

version = "${property("mod.version")}+${sc.current.version}"
base.archivesName = property("mod.id") as String

val requiredJava = when {
    sc.current.parsed >= "26.1"   -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    sc.current.parsed >= "1.18"   -> JavaVersion.VERSION_17
    sc.current.parsed >= "1.17"   -> JavaVersion.VERSION_16
    else                          -> JavaVersion.VERSION_1_8
}

// ---------------------------------------------------------------
// Repositories
// ---------------------------------------------------------------
repositories {
    /**
     * Restricts dependency search of the given [groups] to the [maven URL][url],
     * improving the setup speed.
     */
    fun strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
        forRepository { maven(url) { name = alias } }
        filter { groups.forEach(::includeGroup) }
    }
    strictMaven("https://www.cursemaven.com",     "CurseForge", "curse.maven")
    strictMaven("https://api.modrinth.com/maven", "Modrinth",   "maven.modrinth")
    strictMaven("https://maven.terraformersmc.com", "Terraformers", "com.terraformersmc")
    strictMaven("https://maven.isxander.dev/releases", "Xander Maven", "dev.isxander")
    strictMaven("https://maven.quiltmc.org/repository/release", "Quilt", "org.quiltmc.parsers")
    mavenCentral()
}

// ---------------------------------------------------------------
// Dependencies
// ---------------------------------------------------------------
dependencies {
    fun fapi(vararg modules: String) {
        for (it in modules) modImplementation(fabricApi.module(it, property("deps.fabric_api") as String))
    }

    minecraft("com.mojang:minecraft:${sc.current.version}")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    fapi("fabric-lifecycle-events-v1", "fabric-resource-loader-v0", "fabric-content-registries-v0")

    modImplementation("com.terraformersmc:modmenu:${property("deps.modmenu")}")
    modImplementation("maven.modrinth:yacl:${property("deps.yacl")}")

    implementation("org.quiltmc.parsers:gson:0.2.1")
    implementation("org.quiltmc.parsers:json:0.2.1")
    implementation("com.twelvemonkeys.common:common-lang:3.12.0")
    implementation("com.twelvemonkeys.common:common-io:3.12.0")
    implementation("com.twelvemonkeys.common:common-image:3.12.0")
    implementation("com.twelvemonkeys.imageio:imageio-core:3.12.0")
    implementation("com.twelvemonkeys.imageio:imageio-metadata:3.12.0")
    implementation("com.twelvemonkeys.imageio:imageio-webp:3.12.0")
}

// ---------------------------------------------------------------
// Loom configuration
// ---------------------------------------------------------------
val accesswidener = when {
    sc.current.parsed >= "26.1" -> "blocktuner.unobfuscated.accesswidener"
    else                        -> "blocktuner.obfuscated.accesswidener"
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")
    accessWidenerPath = rootProject.file("src/main/resources/$accesswidener")

    decompilerOptions.named("vineflower") {
        options.put("mark-corresponding-synthetics", "1") // Adds names to lambdas - useful for mixins
    }

    runConfigs.all {
        ideConfigGenerated(true)
        vmArgs("-Dmixin.debug.export=true") // Exports transformed classes for debugging
        runDir = "../../run"                // Shares the run directory between versions
    }
}

// ---------------------------------------------------------------
// Java
// ---------------------------------------------------------------
java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava
}

// ---------------------------------------------------------------
// Resource processing — injects properties into JSON resources
// ---------------------------------------------------------------
val fabricApiKey =
    if (sc.current.parsed <= "1.19.2") "fabric"
    else "fabric-api"

tasks {
    processResources {
        val props = mapOf(
            "id"            to project.property("mod.id"),
            "name"          to project.property("mod.name"),
            "version"       to project.property("mod.version"),
            "minecraft"     to project.property("mod.mc_dep"),
            "fabricLoader"  to project.property("build.fabric_loader"),
            "fabricAPI"     to project.property("build.fabric_api"),
            "yacl"          to project.property("build.yacl"),
            "fabricApiKey"  to fabricApiKey,
            "accesswidener" to accesswidener
        )
        inputs.properties(props)
        filesMatching("fabric.mod.json") { expand(props) }

        val mixinJava   = "JAVA_${requiredJava.majorVersion}"
        filesMatching("*.mixins.json") {
            expand(mapOf("java" to mixinJava))
        }
    }

    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }

// ---------------------------------------------------------------
// Jar naming: <id>-v<version>-mc<mc>.jar
// ---------------------------------------------------------------
    named<AbstractArchiveTask>("remapJar") {
        archiveFileName.set(
            "${project.property("mod.id")}-v${project.property("mod.version")}-mc${sc.current.version}.jar"
        )
    }

    named<AbstractArchiveTask>("sourcesJar") {
        archiveFileName.set(
            "${project.property("mod.id")}-v${project.property("mod.version")}-mc${sc.current.version}-sources.jar"
        )
    }
// ---------------------------------------------------------------
// Build helpers: copy outputs into a shared build/libs/<version>/
// ---------------------------------------------------------------

    register<Copy>("buildAndCollect") {
        group = "build"
        from(remapJar.map { it.archiveFile }, remapSourcesJar.map { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${project.property("mod.version")}"))
        dependsOn("build")
    }

    register<Copy>("buildAndCollectRemapped") {
        group = "build"
        from(remapJar.map { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${project.property("mod.version")}/remapped"))
        dependsOn("build")
    }

    // Used by root task buildAllVersionsTemp: build/libs/temp/ is cleared first, then every version copies here
    register<Copy>("buildAndCollectTemp") {
        group = "build"
        from(remapJar.map { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs/temp"))
        dependsOn("build")
        mustRunAfter(":cleanTempLibs")
    }

    register<Copy>("buildAndCollectSources") {
        group = "build"
        from(remapSourcesJar.map { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${project.property("mod.version")}/sources"))
        dependsOn("build")
    }
}

// ---------------------------------------------------------------
// Publishes builds to Modrinth and Curseforge
// with changelog from the CHANGELOG.md file only on the final release version
//
// uncomment after enabling mod-publish-plugin above
// and filling in publish.modrinth / publish.curseforge in
// root/gradle.properties.
// ---------------------------------------------------------------

val changelogReleaseVersion = rootProject.extra["publish.changelogReleaseVersion"] as String
val publishChangelog =
    if (sc.current.version == changelogReleaseVersion) rootProject.file("CHANGELOG.md").readText()
    else ""

publishMods {
    file           = tasks.remapJar.flatMap { it.archiveFile }
    additionalFiles.from(tasks.remapSourcesJar.flatMap { it.archiveFile })
    displayName    = "${property("mod.name")} v${property("mod.version")} for mc${property("mod.mc_title")}"
    version        = "v${property("mod.version")}-mc${sc.current.version}"
    changelog      = publishChangelog
    type           = STABLE
    modLoaders.add("fabric")

    dryRun = providers.environmentVariable("MODRINTH_TOKEN").getOrNull() == null
        // || providers.environmentVariable("CURSEFORGE_TOKEN").getOrNull() == null

// Strongly recommend that you save the token in your PC’s environment variables.

    modrinth {
        projectId   = property("publish.modrinth") as String
        accessToken = providers.environmentVariable("MODRINTH_TOKEN")
        minecraftVersions.addAll(property("mod.mc_targets").toString().split(' '))
        requires {
            slug = "fabric-api"
        }
    }

    /*
    curseforge {
        projectId   = property("publish.curseforge") as String
        accessToken = providers.environmentVariable("CURSEFORGE_TOKEN")
        minecraftVersions.addAll(property("mod.mc_targets").toString().split(' '))
        requires {
            slug = "fabric-api"
        }
    }
    */
}

tasks.named("publishModrinth") {
    dependsOn("remapJar")
}

/*
tasks.named("publishCurseforge") {
    dependsOn("remapJar")
}
*/
