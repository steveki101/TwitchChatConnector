# Twitch Chat Connector

**Twitch Chat Connector** is a client-side Minecraft mod that integrates Twitch chat directly into your in-game chat. Read messages, reply to them, moderate chat, and search through your session history without ever minimizing the game.

## Features

* **Two Operating Modes:**
  * **Anonymous (default):** Works right out of the box with no tokens or authentication—just enter a channel name (read-only).
  * **Authenticated:** Full support for sending messages, replying, and moderation (deleting messages and issuing timeouts).
* **Enhanced Chat Display:**
  * Colored usernames (matching Twitch).
  * Moderator badge `[M]`.
  * Clear reply formatting: `Author → Recipient: message`.
  * Clickable `[X]` (delete) and `[R]` (reply) buttons next to messages in authenticated mode.
* **Built-in GUI Screens:**
  * In-game mod configuration (`/tcconfig`).
  * Session chat history viewer with **real-time search**, scrolling, and `.txt` export (`/tclog`).

## Requirements

* **Minecraft:** `26.3`
* **Mod Loader:** Fabric Loader
* **Dependencies:** Fabric API
* **Java:** `25` or higher

> **Note:** This mod is strictly client-side—you do not need to install it on the server. No third-party networking or GUI libraries are required.

## Commands

| Command | Description | Mode |
| :--- | :--- | :--- |
| `/tcstart` | Connect to the configured channel's chat (clears the previous session's history). | Any |
| `/tcstop` | Disconnect from Twitch chat. | Any |
| `/tc <text>` | Send a message to Twitch chat. | Authenticated |
| `/tcreply <msgId> <text>` | Reply to a specific message (easiest to use via the `[R]` button in chat). | Authenticated |
| `/tcdel <msgId>` | Delete a message via the Twitch Helix API (easiest to use via the `[X]` button in chat). | Authenticated (moderator rights) |
| `/tctimeout <user> <seconds> [reason]` | Issue a timeout to a user for the specified duration with an optional reason. | Authenticated (moderator rights) |
| `/tcconfig` | Open the in-game mod configuration menu. | Any |
| `/tclog` | Open the session chat history viewer with search and an **Export** button. | Any |

## Configuration

The configuration file is generated automatically at `config/twitchchatbridge.json`, and is most easily edited in-game using `/tcconfig`.

### Config Fields

* **`channel`** *(default: `"steveki101"`)*  
  The Twitch channel name (without `#` or a URL—e.g., `xQc`).
* **`username`** *(optional)*  
  Your Twitch login name. Leave empty for anonymous mode (read-only).
* **`oauthToken`** *(optional)*  
  Your Twitch OAuth token **without the `oauth:` prefix**. Required for sending messages, replying, and moderation.
* **`clientId`** *(optional)*  
  The Client ID of your Twitch application (used alongside `oauthToken` for moderation via the Helix API: deleting messages and timeouts).

### Operating Modes

1. **Anonymous Mode (read-only):**  
   Activated automatically if `username` or `oauthToken` is left empty. The mod connects as a guest and displays chat messages (`[X]` and `[R]` buttons are hidden).
2. **Authenticated Mode (full access):**  
   Fill in `channel`, `username`, `oauthToken` (without `oauth:`), and `clientId`. Sending messages, replying, and moderation will become available.

> **Important:** After saving changes in `/tcconfig`, restart the connection manually using `/tcstop` and `/tcstart`.

## Exporting Logs

In the `/tclog` screen, you can click the **Export** button to save the current session's chat history in UTF-8 encoding to:

```text
<game folder>/twitch_logs/twitch_log_yyyy-MM-dd_HH-mm-ss.txt
```