package com.example.jainpanchang

import java.io.File

internal fun screenshotFile(fileName: String): File {
    val cwd = File(".").canonicalFile
    val repoRoot = if (cwd.name == "app") cwd.parentFile else cwd
    val dir = File(repoRoot, "docs/screenshots")
    dir.mkdirs()
    return File(dir, fileName)
}
