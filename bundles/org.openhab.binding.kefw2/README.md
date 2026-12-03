# KEF W2 Binding

This binding controls KEF wireless speakers built on the W2 platform.
It uses the local HTTP API of the speaker, so no cloud account is needed.
Changes made with the KEF app, the remote or the speaker itself show up in openHAB immediately.

## Supported Things

| Thing Type | Description                                                     |
|------------|-----------------------------------------------------------------|
| `speaker`  | A KEF W2 speaker, such as the LSX II, LS50 Wireless II or LS60  |

Tested models: LSX II.

## Discovery

Speakers are discovered automatically through mDNS (`_kef-info._tcp`).
They are identified by their MAC address, so a speaker that gets a new IP address is still recognized.
If discovery does not work in your network, add the speaker manually with its IP address or hostname.

## Thing Configuration

| Name              | Type    | Description                                | Default | Required | Advanced |
|-------------------|---------|--------------------------------------------|---------|----------|----------|
| `hostname`        | text    | Hostname or IP address of the speaker      | N/A     | yes      | no       |
| `refreshInterval` | integer | Interval in seconds for a full refresh     | 60      | no       | yes      |

## Channels

| Channel   | Type   | Read/Write | Description                                                                    |
|-----------|--------|------------|--------------------------------------------------------------------------------|
| `power`   | Switch | RW         | Power on or put the speaker in standby                                         |
| `source`  | String | RW         | Input source: `wifi`, `bluetooth`, `tv`, `optical`, `coaxial`, `analog`, `usb` |
| `volume`  | Dimmer | RW         | Volume from 0 to 100                                                           |
| `mute`    | Switch | RW         | Mute                                                                           |
| `control` | Player | RW         | Play/pause, next and previous track                                            |
| `title`   | String | R          | Title of the current track                                                     |
| `artist`  | String | R          | Artist of the current track                                                    |
| `album`   | String | R          | Album of the current track                                                     |
| `cover`   | Image  | R          | Cover art of the current track (advanced)                                      |

Not every model has every input.
For example, the LSX II has no coaxial input.

## Full Example

### `kefw2.things` Example

```java
Thing kefw2:speaker:living "KEF LSX II" [ hostname="192.168.1.50", refreshInterval=60 ]
```

### `kefw2.items` Example

```java
Switch KEF_Power   "Power"          { channel="kefw2:speaker:living:power" }
String KEF_Source  "Source"         { channel="kefw2:speaker:living:source" }
Dimmer KEF_Volume  "Volume [%d %%]" { channel="kefw2:speaker:living:volume" }
Switch KEF_Mute    "Mute"           { channel="kefw2:speaker:living:mute" }
Player KEF_Control "Control"        { channel="kefw2:speaker:living:control" }
String KEF_Title   "Title [%s]"     { channel="kefw2:speaker:living:title" }
String KEF_Artist  "Artist [%s]"    { channel="kefw2:speaker:living:artist" }
String KEF_Album   "Album [%s]"     { channel="kefw2:speaker:living:album" }
Image  KEF_Cover   "Cover"          { channel="kefw2:speaker:living:cover" }
```

### `kefw2.sitemap` Example

```perl
sitemap kefw2 label="KEF Speaker" {
    Frame label="Living Room" {
        Switch    item=KEF_Power
        Selection item=KEF_Source
        Slider    item=KEF_Volume
        Switch    item=KEF_Mute
        Default   item=KEF_Control
        Text      item=KEF_Title
        Text      item=KEF_Artist
        Text      item=KEF_Album
        Image     item=KEF_Cover
    }
}
```
