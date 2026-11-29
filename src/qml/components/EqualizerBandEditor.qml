import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import "../theme"

SettingsCard {
    id: editor
    property string controlPrefix: "peq"
    required property var bands
    required property var bandColors
    property int selectedBand: 0
    property bool editable: true
    readonly property var band: bands[selectedBand]
    readonly property bool bandHasGain: band.type < 3
    signal bandRequested(int index)
    signal bandEdited(string field, var value)

    title: "频段 " + (selectedBand + 1)
    objectName: editor.controlPrefix + "BandCard"
    Layout.minimumWidth: 0
    Layout.alignment: Qt.AlignTop
    headingActions: ToggleButton {
        objectName: editor.controlPrefix + "BandEnabled"
        enabled: editor.editable
        text: "启用"
        checked: editor.band.enabled
        Accessible.name: "启用当前频段"
        onClicked: editor.bandEdited("enabled", checked)
    }

    GridLayout {
        id: bandStrip
        objectName: editor.controlPrefix + "BandStrip"
        Layout.fillWidth: true
        columns: width >= 8 * Math.round(29 * Theme.fontScale) + 35 ? 8 : 4
        columnSpacing: 5
        rowSpacing: 5
        Repeater {
            model: editor.bands.length
            delegate: Button {
                id: bandButton
                required property int index
                readonly property color bandColor: editor.bandColors[index]
                objectName: editor.controlPrefix + "BandSelect-" + index
                Layout.fillWidth: true
                Layout.minimumWidth: 0
                Layout.preferredWidth: 1
                implicitHeight: Theme.controlHeight
                hoverEnabled: true
                checked: editor.selectedBand === index
                Accessible.role: Accessible.RadioButton
                Accessible.checked: checked
                Accessible.name: "频段 " + (index + 1)
                onClicked: editor.bandRequested(index)
                contentItem: Item {
                    Row {
                        anchors.centerIn: parent
                        spacing: 4
                        Rectangle {
                            width: 5; height: 5; radius: 2.5
                            anchors.verticalCenter: parent.verticalCenter
                            color: bandButton.bandColor
                            opacity: editor.bands[bandButton.index].enabled ? 1 : 0.35
                        }
                        UiText {
                            text: bandButton.index + 1
                            basePixelSize: 13
                            font.weight: bandButton.checked ? Font.DemiBold : Font.Medium
                            color: bandButton.checked ? Theme.text : Theme.secondary
                        }
                    }
                }
                background: Rectangle {
                    radius: 8
                    color: bandButton.checked ? Qt.rgba(bandButton.bandColor.r, bandButton.bandColor.g, bandButton.bandColor.b, 0.14)
                        : bandButton.hovered ? Theme.hover : Theme.background
                    border.width: bandButton.checked || bandButton.activeFocus ? 1 : 0
                    border.color: bandButton.activeFocus ? Theme.accent : bandButton.bandColor
                }
            }
        }
    }
    SettingsChoices {
        id: filterChoice
        objectName: editor.controlPrefix + "BandType"
        enabled: editor.editable
        Layout.fillWidth: true
        Layout.minimumWidth: 0
        Accessible.name: "滤波类型"
        model: ["峰值", "低架", "高架", "高通", "低通", "陷波"]
        currentIndex: editor.band.type
        onActivated: index => editor.bandEdited("type", index)
    }
    GridLayout {
        id: parameters
        objectName: editor.controlPrefix + "Parameters"
        Layout.fillWidth: true
        columnSpacing: 10
        rowSpacing: 8
        readonly property int cellWidth: Math.round(148 * Theme.fontScale)
        columns: editor.bandHasGain && width >= 3 * cellWidth + 20 ? 3 : width >= 2 * cellWidth + 10 ? 2 : 1
        RowLayout {
            Layout.fillWidth: true
            Layout.minimumWidth: 0
            UiText { text: "频率"; basePixelSize: 12; color: Theme.secondary }
            EqualizerValue {
                objectName: editor.controlPrefix + "Frequency"
                enabled: editor.editable
                readOnly: !editor.editable
                Layout.fillWidth: true
                Layout.minimumWidth: 0
                from: 20; to: 20000; amount: editor.band.frequency; unit: " Hz"
                Accessible.name: "频率，赫兹"
                onEdited: amount => editor.bandEdited("frequency", amount)
            }
        }
        RowLayout {
            Layout.fillWidth: true
            Layout.minimumWidth: 0
            visible: editor.bandHasGain
            UiText { text: "增益"; basePixelSize: 12; color: Theme.secondary }
            EqualizerValue {
                objectName: editor.controlPrefix + "Gain"
                enabled: editor.editable
                readOnly: !editor.editable
                Layout.fillWidth: true
                Layout.minimumWidth: 0
                from: -180; to: 180; scaleFactor: 10; amount: editor.band.gain; unit: " dB"
                Accessible.name: "频段增益，分贝"
                onEdited: amount => editor.bandEdited("gain", amount)
            }
        }
        RowLayout {
            Layout.fillWidth: true
            Layout.minimumWidth: 0
            UiText { text: "Q 值"; basePixelSize: 12; color: Theme.secondary }
            EqualizerValue {
                objectName: editor.controlPrefix + "Q"
                enabled: editor.editable
                readOnly: !editor.editable
                Layout.fillWidth: true
                Layout.minimumWidth: 0
                from: 10; to: 1800; scaleFactor: 100; stepSize: 5; amount: editor.band.q
                Accessible.name: "Q 值"
                onEdited: amount => editor.bandEdited("q", amount)
            }
        }
    }
}
