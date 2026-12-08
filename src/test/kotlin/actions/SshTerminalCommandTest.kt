package org.kavo.uploader.actions

import org.junit.Assert.assertEquals
import org.junit.Test
import org.kavo.uploader.settings.ServerProfile

class SshTerminalCommandTest {
    private val profile = ServerProfile(name = "serve", host = "example.com", port = 22, username = "deploy")

    @Test
    fun `the default port is not spelled out`() {
        assertEquals("ssh 'deploy@example.com'", sshTerminalCommand(profile, null, ""))
    }

    @Test
    fun `a custom port is passed with -p`() {
        assertEquals(
            "ssh -p 2222 'deploy@example.com'",
            sshTerminalCommand(profile.copy(port = 2222), null, ""),
        )
    }

    @Test
    fun `an open-in-folder session forces a tty and starts in that folder`() {
        assertEquals(
            """ssh -t 'deploy@example.com' 'cd '\''/opt/app'\'' 2>/dev/null; exec ${'$'}SHELL -l'""",
            sshTerminalCommand(profile, null, "/opt/app"),
        )
    }

    @Test
    fun `quotes in the folder survive the nested quoting`() {
        assertEquals(
            """ssh -t 'deploy@example.com' 'cd '\''/tmp/it'\''\'\'''\''s'\'' 2>/dev/null; exec ${'$'}SHELL -l'""",
            sshTerminalCommand(profile, null, "/tmp/it's"),
        )
    }

    @Test
    fun `a stored password rides the askpass helper and the helper cleans itself up`() {
        assertEquals(
            "SSH_ASKPASS='/tmp/ask.sh' SSH_ASKPASS_REQUIRE=force ssh 'deploy@example.com'" +
                "; rm -f '/tmp/ask.sh'",
            sshTerminalCommand(profile, "/tmp/ask.sh", ""),
        )
    }

    @Test
    fun `the askpass wrapper keeps the tty and the folder command`() {
        val command = sshTerminalCommand(profile.copy(port = 2222), "/tmp/ask.sh", "/opt/app")
        assertEquals(
            true,
            command.startsWith("SSH_ASKPASS='/tmp/ask.sh' SSH_ASKPASS_REQUIRE=force ssh -t -p 2222 "),
        )
        assertEquals(
            true,
            command.endsWith(
                """'cd '\''/opt/app'\'' 2>/dev/null; exec ${'$'}SHELL -l'; rm -f '/tmp/ask.sh'""",
            ),
        )
    }
}
