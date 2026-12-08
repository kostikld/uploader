package org.kavo.uploader.actions

import com.intellij.openapi.project.Project
import org.jetbrains.plugins.terminal.TerminalToolWindowManager
import org.kavo.uploader.MyMessageBundle
import org.kavo.uploader.UploaderNotifications
import org.kavo.uploader.settings.PasswordStore
import org.kavo.uploader.settings.ServerProfile
import org.kavo.uploader.upload.createAskpass
import org.kavo.uploader.upload.escapeSingleQuoteShell
import org.kavo.uploader.upload.quoteForRemoteShell

/**
 * The command line typed into a terminal tab to open an interactive ssh session to [profile].
 * [askpassPath] points at a helper that answers the password prompt, and the line removes it once
 * the session ends. [remoteDir] makes the session change to that folder first - only the SSH
 * session reads it, copying and uploading never do.
 */
internal fun sshTerminalCommand(profile: ServerProfile, askpassPath: String?, remoteDir: String): String {
    val ssh = mutableListOf("ssh")
    // A remote command normally ends the session with the command itself; -t keeps a pseudo-tty so
    // the login shell the remote command execs stays interactive.
    if (remoteDir.isNotBlank()) ssh += "-t"
    if (profile.port != 22) ssh += listOf("-p", profile.port.toString())
    ssh += quoteForRemoteShell("${profile.username}@${profile.host}")
    if (remoteDir.isNotBlank()) {
        // The whole remote command sits in single quotes, so its inner quoting is escaped again;
        // `2>/dev/null` lets a missing folder fall back to the login home instead of closing the tab.
        val remote = "cd " + quoteForRemoteShell(remoteDir) + " 2>/dev/null; exec \$SHELL -l"
        ssh += "'" + escapeSingleQuoteShell(remote) + "'"
    }
    val command = ssh.joinToString(" ")
    return when (askpassPath) {
        null -> command
        else -> "SSH_ASKPASS=${quoteForRemoteShell(askpassPath)} SSH_ASKPASS_REQUIRE=force $command" +
            "; rm -f ${quoteForRemoteShell(askpassPath)}"
    }
}

/**
 * Opens an interactive ssh session to [profile] in a new IDE Terminal tab named after it.
 * A stored password rides a short-lived askpass helper - the same mechanism the rsync upload
 * uses - while a server without one falls back to interactive login or keys. Windows is the
 * fallback too: OpenSSH there does not support SSH_ASKPASS_REQUIRE.
 */
fun openSshSession(project: Project, profile: ServerProfile) {
    if (profile.host.isBlank() || profile.username.isBlank()) {
        UploaderNotifications.error(project, MyMessageBundle.message("server.ssh.missing.host", profile.name))
        return
    }
    val password = PasswordStore.passwordBytes(profile)
    val helper = if (password != null && !isWindows()) createAskpass(password) else null
    try {
        val command = sshTerminalCommand(profile, helper?.absolutePath, profile.sshDir.trim())
        val workingDir = project.basePath ?: System.getProperty("user.home")
        TerminalToolWindowManager.getInstance(project)
            .createLocalShellWidget(workingDir, profile.name)
            .executeCommand(command)
    } catch (error: Exception) {
        // Without a running ssh the `rm -f` at the end of the command never gets its turn.
        helper?.delete()
        UploaderNotifications.error(
            project,
            MyMessageBundle.message(
                "server.ssh.failed",
                profile.name,
                error.message ?: error.javaClass.simpleName,
            ),
        )
    }
}

private fun isWindows(): Boolean =
    System.getProperty("os.name").lowercase().contains("windows")
