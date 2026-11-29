import QtQuick
import "../theme"

Item {
    id: marker
    property string provider: ""
    property string sourceName: ""
    property string logoObjectName: ""
    readonly property var platform: ({
        netease: ["网易云", "netease.ico"],
        qq: ["QQ 音乐", "qq.ico"],
        qishui: ["汽水", "qishui.svg"],
        kugou: ["酷狗", "kugou.png"],
        bilibili: ["B站", "bilibili.ico"]
    })[provider]
    readonly property int mode: settingsBridge.values.cloudSongMarkMode
    readonly property string logo: platform ? "qrc:/music-platforms/" + platform[1] : ""
    visible: mode !== 0 && (provider.length > 0 || sourceName.length > 0)
    implicitWidth: Math.ceil(18 * Theme.fontScale)
    implicitHeight: implicitWidth
    width: implicitWidth
    height: implicitHeight
    Accessible.name: sourceName || (platform ? platform[0] : "云端")

    Symbol {
        anchors.fill: parent
        visible: marker.mode === 1 || !marker.logo
        name: "cloud"
        color: Theme.secondary
    }
    Image {
        objectName: marker.logoObjectName
        anchors.fill: parent
        visible: marker.mode === 2 && !!marker.logo
        source: visible ? marker.logo : ""
        sourceClipRect: marker.provider === "kugou" ? Qt.rect(0, 0, 160, 160) : Qt.rect(0, 0, 0, 0)
        fillMode: Image.PreserveAspectFit
        mipmap: true
    }
}
