package org.kavo.uploader.settings

import com.intellij.util.xmlb.XmlSerializer
import org.jdom.Element
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * `localDir` is the renamed `basePath`: configurations saved earlier carry the old option name, so
 * writing keeps using it and loading it must land the value in the renamed property.
 */
class LocalDirPersistenceTest {
    @Test
    fun `the renamed property still persists under its old option name`() {
        val state = SftpSettingsState(
            servers = mutableListOf(
                ServerProfile(id = "local", name = "Local", type = ServerType.LOCAL, localDir = "/copy/here"),
            ),
        )
        val element = Element("config")

        XmlSerializer.serializeInto(state, element)

        assertEquals("/copy/here", optionValue(serverElement(element), "basePath"))
        assertEquals(null, optionValue(serverElement(element), "localDir"))
    }

    @Test
    fun `a configuration saved under the old name loads into the renamed property`() {
        val element = Element("config").apply {
            addContent(
                Element("option").apply {
                    setAttribute("name", "servers")
                    addContent(
                        Element("list").apply {
                            addContent(
                                Element("ServerProfile").apply {
                                    addContent(option("id", "local"))
                                    addContent(option("type", "LOCAL"))
                                    addContent(option("basePath", "/copy/here"))
                                },
                            )
                        },
                    )
                },
            )
        }

        val state = XmlSerializer.deserialize(element, SftpSettingsState::class.java)

        assertEquals("/copy/here", state.servers.single().localDir)
    }

    private fun option(name: String, value: String) =
        Element("option").apply {
            setAttribute("name", name)
            setAttribute("value", value)
        }

    private fun serverElement(config: Element): Element =
        config.getChildren("option")
            .first { it.getAttributeValue("name") == "servers" }
            .getChild("list")
            .getChild("ServerProfile")

    private fun optionValue(profileElement: Element, name: String): String? =
        profileElement.getChildren("option")
            .firstOrNull { it.getAttributeValue("name") == name }
            ?.getAttributeValue("value")
}
