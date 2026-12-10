version = "1.0.0" // Plugin version. Increment this to trigger an update
description = "Lets you change your decorations"

aliucord {
    // Changelog of your plugin
    changelog.set(
        """
        # 1.0.0
        * Initial plugin release!
        """.trimIndent(),
    )

    // Excludes this plugin from publishing and global plugin repositories.
    // Set this to false if the plugin is unfinished
    deploy.set(true)
}
