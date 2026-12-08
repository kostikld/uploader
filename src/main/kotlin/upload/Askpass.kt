package org.kavo.uploader.upload

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files

// A helper script that answers the ssh password prompt, shared by the rsync upload and the
// "Open SSH Session" terminal command. The caller owns the file and deletes it once ssh is done.
internal fun createAskpass(password: ByteArray): File {
    val passwordText = String(password, StandardCharsets.UTF_8)
    val tmpDir = File(System.getProperty("java.io.tmpdir"))
    val helper = File.createTempFile("sftp-uploader-askpass-", ".sh", tmpDir)
    val script =
        "#!/bin/sh\nprintf '%s\\n' '" + escapeSingleQuoteShell(passwordText) + "'\n"
    Files.write(helper.toPath(), script.toByteArray(StandardCharsets.UTF_8))
    helper.setExecutable(true, false)
    return helper
}

// SSH_ASKPASS_REQUIRE=force makes OpenSSH (8.4+) use the helper even on a terminal, so a session
// in the IDE Terminal logs in without typing.
internal fun configureAskpass(builder: ProcessBuilder, helper: File) {
    builder.environment().apply {
        put("SSH_ASKPASS", helper.absolutePath)
        put("SSH_ASKPASS_REQUIRE", "force")
        put("DISPLAY", "dummy")
    }
}
