import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import "../theme"

GridLayout {
    id: page
    objectName: "settingsMidiGroup"
    readonly property bool dialogVisible: removeDialog.visible || helpDialog.visible
    readonly property bool twoColumns: width >= Math.round(720 * Theme.fontScale)
    readonly property var soundFonts: Array.from(settingsBridge.midiSoundFonts).sort((a, b) =>
        Number(b.active) - Number(a.active) || Number(b.selected) - Number(a.selected))
    signal importRequested()

    columns: twoColumns ? 2 : 1
    columnSpacing: 12
    rowSpacing: 12

    component SynthesisEffect: RowLayout {
        id: effect
        required property string parameter
        required property string caption
        required property string controlName
        readonly property bool active: settingsBridge.midiSynthesis[parameter]

        Layout.fillWidth: true
        spacing: 8

        ToggleButton {
            objectName: effect.controlName
            text: effect.caption
            checked: effect.active
            onClicked: settingsBridge.setMidiSynthesis(effect.parameter, checked)
        }
        SettingsNumber {
            objectName: effect.controlName + "Level"
            controlPrefix: objectName
            Layout.minimumWidth: 95
            Layout.preferredWidth: 140
            Layout.maximumWidth: 180
            Layout.fillWidth: true
            enabled: effect.active
            opacity: enabled ? 1 : 0.45
            from: 0
            to: 100
            value: settingsBridge.midiSynthesis[effect.parameter + "Level"]
            Accessible.name: effect.caption + "强度"
            onValueModified: settingsBridge.setMidiSynthesis(effect.parameter + "Level", value)
        }
        Item { Layout.fillWidth: true }
    }

    SettingsCard {
        objectName: "midiSoundFontsCard"
        title: "音色库"
        Layout.minimumWidth: 0
        Layout.preferredWidth: page.twoColumns ? (page.width - page.columnSpacing) * 0.54 : page.width
        Layout.alignment: Qt.AlignTop
        headingActions: RowLayout {
            spacing: 8
            ShellButton {
                objectName: "chooseMidiSoundFont"
                text: settingsBridge.midiSoundFontBusy ? "正在导入…" : "导入 SF2 / SF3…"
                enabled: !settingsBridge.midiSoundFontBusy
                onClicked: page.importRequested()
            }
            ToolButton {
                id: midiHelp
                objectName: "midiHelpQuestion"
                Layout.preferredWidth: 24
                Layout.preferredHeight: 24
                text: "?"
                hoverEnabled: true
                Accessible.name: "MIDI 功能说明"
                background: Rectangle { radius: 12; color: Theme.hover; border.color: midiHelp.activeFocus ? Theme.accent : Theme.border }
                onClicked: helpDialog.open()
                HintBubble { visible: midiHelp.hovered; text: "MIDI 功能说明" }
            }
        }

        GridLayout {
            id: fontGrid
            objectName: "midiSoundFontGrid"
            Layout.fillWidth: true
            Layout.minimumWidth: 0
            columns: page.soundFonts.length > 1 && width >= 2 * Math.round(212 * Theme.fontScale) + columnSpacing ? 2 : 1
            uniformCellWidths: true
            columnSpacing: 8
            rowSpacing: 8

            Repeater {
                model: page.soundFonts
                delegate: Rectangle {
                    id: fontRow
                    required property var modelData
                    objectName: "midiSoundFontCard-" + modelData.id
                    readonly property string usage: modelData.active ? "本次启动" : modelData.selected ? "下次启动" : ""
                    Layout.fillWidth: true
                    Layout.fillHeight: true
                    Layout.minimumWidth: 0
                    implicitHeight: details.implicitHeight + 20
                    radius: 8
                    color: modelData.selected ? Theme.selected : Theme.background
                    border.color: Theme.border

                    GridLayout {
                        id: details
                        anchors.left: parent.left
                        anchors.right: parent.right
                        anchors.top: parent.top
                        anchors.margins: 10
                        columns: fontGrid.columns === 2 ? 1 : 2
                        columnSpacing: 8
                        rowSpacing: 8

                        ColumnLayout {
                            Layout.fillWidth: true
                            Layout.minimumWidth: 0
                            spacing: 3
                            UiText {
                                id: soundFontName
                                Layout.fillWidth: true
                                text: fontRow.modelData.name
                                textFormat: Text.PlainText
                                wrapMode: Text.Wrap
                                maximumLineCount: 3
                                elide: Text.ElideRight
                                basePixelSize: 14
                                HoverHandler { id: fontNameHover }
                                HintBubble { visible: fontNameHover.hovered && soundFontName.truncated; text: soundFontName.text }
                            }
                            UiText {
                                Layout.fillWidth: true
                                text: fontRow.modelData.format + " · " + (fontRow.modelData.size / 1048576).toFixed(1) + " MB"
                                    + (fontRow.modelData.available ? "" : " · 文件不可用")
                                textFormat: Text.PlainText
                                wrapMode: Text.Wrap
                                basePixelSize: 12
                                color: Theme.secondary
                            }
                            UiText {
                                objectName: "midiSoundFontSelectedLabel-" + fontRow.modelData.id
                                Layout.fillWidth: true
                                visible: text.length > 0
                                text: fontRow.usage
                                wrapMode: Text.Wrap
                                basePixelSize: 12
                                color: fontRow.modelData.selected ? Theme.accent : Theme.secondary
                            }
                        }

                        RowLayout {
                            visible: (!fontRow.modelData.selected && fontRow.modelData.available) || fontRow.modelData.removable
                            spacing: 8
                            ShellButton {
                                objectName: "useMidiFont-" + fontRow.modelData.id
                                text: "选用"
                                flat: true
                                visible: !fontRow.modelData.selected && fontRow.modelData.available
                                enabled: !settingsBridge.midiSoundFontBusy
                                Accessible.description: "下次启动时使用此音色库"
                                onClicked: settingsBridge.useMidiSoundFont(fontRow.modelData.id)
                            }
                            ShellButton {
                                objectName: "removeMidiFont-" + fontRow.modelData.id
                                text: "移除"
                                flat: true
                                visible: fontRow.modelData.removable
                                enabled: !settingsBridge.midiSoundFontBusy
                                onClicked: {
                                    removeDialog.fontId = fontRow.modelData.id
                                    removeDialog.fontName = fontRow.modelData.name
                                    removeDialog.open()
                                }
                            }
                        }
                    }
                }
            }
        }
        UiText {
            objectName: "midiSoundFontHint"
            Layout.fillWidth: true
            text: settingsBridge.midiSoundFontStatus ||
                (settingsBridge.midiSoundFontRestartRequired ? "已选择音色库，下次启动生效。" : "选用音色库后，下次启动生效。")
            textFormat: Text.PlainText
            wrapMode: Text.Wrap
            basePixelSize: 12
            color: Theme.secondary
        }
    }

    ColumnLayout {
        Layout.fillWidth: true
        Layout.minimumWidth: 0
        Layout.preferredWidth: page.twoColumns ? (page.width - page.columnSpacing) * 0.46 : page.width
        Layout.alignment: Qt.AlignTop
        spacing: 12

        SettingsCard {
            title: "合成效果"
            SynthesisEffect { parameter: "reverb"; caption: "混响"; controlName: "midiReverb" }
            SynthesisEffect { parameter: "chorus"; caption: "合唱"; controlName: "midiChorus" }
        }
        SettingsCard {
            title: "合成参数"
            SettingsRow {
                label: "采样插值"
                SettingsChoices {
                    objectName: "midiInterpolation"
                    width: parent.width
                    model: ["四阶（默认）", "Sinc"]
                    currentIndex: settingsBridge.midiSynthesis.interpolation === 7 ? 1 : 0
                    Accessible.name: "采样插值"
                    onActivated: index => settingsBridge.setMidiSynthesis("interpolation", index === 1 ? 7 : 4)
                }
            }
            SettingsRow {
                label: "最大复音数"
                SettingsNumber {
                    objectName: "midiPolyphony"
                    controlPrefix: objectName
                    suffix: ""
                    from: 128
                    to: 2048
                    stepSize: 128
                    value: settingsBridge.midiSynthesis.polyphony
                    Accessible.name: "最大复音数"
                    onValueModified: settingsBridge.setMidiSynthesis("polyphony", value)
                }
            }
            ShellButton {
                objectName: "resetMidiSynthesis"
                text: "恢复默认声音"
                flat: true
                onClicked: settingsBridge.resetMidiSynthesis()
            }
            UiText {
                objectName: "midiSynthesisStatus"
                Layout.fillWidth: true
                text: settingsBridge.midiSynthesisRestartRequired ? "声音参数已保存，待下次启动生效。" : "声音参数在下次启动时应用。"
                basePixelSize: 12
                color: settingsBridge.midiSynthesisRestartRequired ? Theme.accent : Theme.secondary
                wrapMode: Text.Wrap
            }
        }
    }

    ConfirmDialog {
        id: helpDialog
        objectName: "midiHelpDialog"
        parent: page.Overlay.overlay
        title: "MIDI 功能说明"
        modal: true
        standardButtons: Dialog.Close
        width: Math.min(480, parent ? parent.width - 24 : 480)
        height: Math.min(implicitHeight, parent ? parent.height - 24 : implicitHeight)
        anchors.centerIn: parent
        closePolicy: Popup.CloseOnEscape | Popup.CloseOnPressOutside
        contentItem: ScrollView {
            id: helpScroll
            implicitHeight: helpText.implicitHeight
            contentWidth: availableWidth
            contentHeight: helpText.implicitHeight
            clip: true
            ScrollBar.horizontal.policy: ScrollBar.AlwaysOff
            UiText {
                id: helpText
                objectName: "midiHelpText"
                width: helpScroll.availableWidth
                textFormat: Text.PlainText
                wrapMode: Text.Wrap
                basePixelSize: 14
                text: "音色库决定 MIDI 乐器的声音。支持 SF2 和 SF3。导入会保存应用副本，移除时保留原文件。正在使用的音色库可切换后重启，再移除。\n\n混响控制空间感和尾音，合唱叠加轻微的音高差异。\n\n采样插值影响变调音质。Sinc 使用更多 CPU。最大复音数限制同时发声的数量，密集乐段可调高。\n\n恢复默认声音会重置合成参数并保留所选音色库。音色库和声音参数仅作用于 MIDI，并在下次启动时应用。"
            }
            SmoothWheelHandler { flickable: helpScroll.contentItem as Flickable }
        }
    }
    ConfirmDialog {
        id: removeDialog
        parent: page.Overlay.overlay
        property string fontId
        property string fontName
        title: "移除音色库"
        standardButtons: Dialog.Ok | Dialog.Cancel
        implicitWidth: Math.min(400, parent ? Math.max(0, parent.width - 24) : 400)
        anchors.centerIn: parent
        contentItem: UiText {
            text: "移除“" + removeDialog.fontName + "”的应用副本？原文件会保留。"
            textFormat: Text.PlainText
            wrapMode: Text.Wrap
            color: Theme.text
        }
        onAccepted: settingsBridge.removeMidiSoundFont(fontId)
    }
}
