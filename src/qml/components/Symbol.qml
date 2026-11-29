import QtQuick
import "../theme"
Item {
    id: image
    property string name: ""
    property color color: Theme.text
    implicitWidth: 22
    implicitHeight: 22
    Loader {
        anchors.fill: parent
        active: image.name === "pause"
        sourceComponent: Item {
            id: pause
            readonly property real pixelRatio: Window.window ? Window.window.devicePixelRatio : 1
            readonly property real size: Math.min(width, height)
            // Equal widths and a whole-pixel gap keep both bars on the same pixel phase.
            readonly property real barWidth: Math.round(size * 5 / 32 * pixelRatio) / pixelRatio
            readonly property real barHeight: Math.round(size * 18 / 32 * pixelRatio) / pixelRatio
            Row {
                anchors.centerIn: parent
                spacing: pause.barWidth
                Repeater {
                    model: 2
                    Rectangle {
                        width: pause.barWidth
                        height: pause.barHeight
                        radius: width / 5
                        antialiasing: true
                        color: image.color
                    }
                }
            }
        }
    }
    Image {
        anchors.fill: parent
        source: image.name.length && image.name !== "pause" ? "image://relaxer/icon/" + image.name + "?color=" + encodeURIComponent(String(image.color)) : ""
        sourceSize.width: 64
        sourceSize.height: 64
        fillMode: Image.PreserveAspectFit
        smooth: true
    }
}
