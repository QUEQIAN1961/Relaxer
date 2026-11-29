import QtQuick
import QtQuick.Controls
import QtQuick.Dialogs
import QtQuick.Layouts
import QtQuick.Window
import "../theme"

GridLayout {
    id: page
    objectName: "vst3PreviewGroup"
    required property var bridge
    readonly property bool dialogVisible: filePicker.visible || folderPicker.visible
    readonly property bool twoColumns: width >= Math.round(760 * Theme.fontScale)
    property int selectedRow: 0
    property string chosenPreset: ""
    signal equalizerRequested()

    columns: twoColumns ? 2 : 1
    columnSpacing: 12
    rowSpacing: 12

    component EffectButton: ShellButton {
        implicitWidth: contentItem.implicitWidth + 20
        leftPadding: 10
        rightPadding: 10
    }

    function loadPlugin(url) {
        const oldCount = bridge.effectCount
        bridge.load(url)
        if (bridge.effectCount > oldCount)
            selectedRow = oldCount
    }

    Connections {
        target: page.bridge
        function onRowsRemoved(parentIndex, first, last) {
            if (page.selectedRow > last)
                page.selectedRow -= last - first + 1
            else if (page.selectedRow >= first)
                page.selectedRow = Math.min(first, page.bridge.effectCount - 1)
        }
        function onModelReset() {
            page.selectedRow = 0
        }
        function onPresetsChanged() {
            page.chosenPreset = ""
        }
    }

    SettingsCard {
        title: "处理顺序"
        objectName: "vst3ChainCard"
        Layout.minimumWidth: 0
        Layout.preferredWidth: page.twoColumns ? (page.width - page.columnSpacing) * 0.61 : page.width
        Layout.alignment: Qt.AlignTop
        headingActions: ShellButton {
            objectName: "toggleVst3ChainInside"
            text: page.bridge.chainBypassed ? "启用 VST3" : "旁路 VST3"
            enabled: page.bridge.hasPlugins
            primary: page.bridge.chainBypassed
            onClicked: page.bridge.setChainBypassed(!page.bridge.chainBypassed)
        }

        UiText {
            objectName: "vst3ChainStatus"
            Layout.fillWidth: true
            text: page.bridge.chainBypassed ? "VST3 已整体旁路，均衡器按自身设置处理。" : "从上到下处理本地立体声音乐。"
            basePixelSize: 12
            color: page.bridge.chainBypassed ? Theme.accent : Theme.secondary
            wrapMode: Text.Wrap
        }
        Flow {
            Layout.fillWidth: true
            spacing: 8
            ShellButton {
                objectName: "vst3AddFile"
                text: "添加插件文件"
                primary: page.bridge.effectCount === 1
                onClicked: filePicker.open()
            }
            ShellButton {
                objectName: "vst3AddFolder"
                text: "添加插件目录"
                onClicked: folderPicker.open()
            }
        }

        ColumnLayout {
            Layout.fillWidth: true
            spacing: 8

            Repeater {
                model: page.bridge
                delegate: Rectangle {
                    id: effect
                    required property int index
                    required property string effectName
                    required property string effectDescription
                    required property bool isPeq
                    required property bool effectLoaded
                    required property bool effectBypassed
                    required property bool canEdit
                    required property bool effectUnloading
                    readonly property bool selected: page.selectedRow === index
                    readonly property string statusText: {
                        if (isPeq)
                            return "内置效果器"
                        if (!effectLoaded || effectUnloading)
                            return effectDescription
                        if (effectBypassed)
                            return "插件已旁路"
                        return page.bridge.chainBypassed ? "随 VST3 效果链旁路" : effectDescription
                    }
                    objectName: "vst3Effect-" + index
                    Layout.fillWidth: true
                    Layout.minimumWidth: 0
                    implicitHeight: effectContent.implicitHeight + 16
                    radius: 8
                    color: selected ? Theme.selected : Theme.background
                    border.color: selected ? Theme.accent : Theme.border

                    function move(direction) {
                        const destination = index + direction
                        page.bridge.moveEffect(index, direction)
                        page.selectedRow = destination
                    }

                    ColumnLayout {
                        id: effectContent
                        anchors.left: parent.left
                        anchors.right: parent.right
                        anchors.top: parent.top
                        anchors.margins: 8
                        spacing: 7

                        ItemDelegate {
                            id: effectSelector
                            objectName: "selectVst3Effect-" + effect.index
                            Layout.fillWidth: true
                            Layout.minimumWidth: 0
                            leftPadding: 4
                            rightPadding: 4
                            topPadding: 3
                            bottomPadding: 3
                            hoverEnabled: true
                            Accessible.name: effect.effectName
                            Accessible.description: effect.statusText
                            Accessible.role: Accessible.RadioButton
                            Accessible.checked: effect.selected
                            onClicked: page.selectedRow = effect.index
                            onDoubleClicked: if (effect.isPeq || (effect.canEdit && !effect.effectUnloading))
                                effect.isPeq ? page.equalizerRequested() : page.bridge.openEditor(effect.index, page.Window.window)

                            contentItem: ColumnLayout {
                                spacing: 3
                                UiText {
                                    Layout.fillWidth: true
                                    Layout.minimumWidth: 0
                                    text: effect.effectName
                                    textFormat: Text.PlainText
                                    wrapMode: Text.Wrap
                                    maximumLineCount: 2
                                    elide: Text.ElideRight
                                    basePixelSize: 14
                                    font.weight: effect.selected ? Font.DemiBold : Font.Medium
                                }
                                UiText {
                                    Layout.fillWidth: true
                                    Layout.minimumWidth: 0
                                    text: effect.statusText
                                    textFormat: Text.PlainText
                                    wrapMode: Text.Wrap
                                    basePixelSize: 12
                                    color: Theme.secondary
                                }
                            }
                            background: Rectangle {
                                radius: 6
                                color: effectSelector.hovered ? Theme.hover : "transparent"
                                border.width: effectSelector.activeFocus ? 1 : 0
                                border.color: Theme.accent
                            }
                        }
                        Flow {
                            Layout.fillWidth: true
                            visible: effect.selected
                            spacing: 5

                            EffectButton {
                                objectName: "vst3EditEffect-" + effect.index
                                text: "编辑"
                                visible: effect.isPeq || effect.canEdit
                                enabled: !effect.effectUnloading
                                onClicked: effect.isPeq ? page.equalizerRequested() : page.bridge.openEditor(effect.index, page.Window.window)
                            }
                            EffectButton {
                                objectName: "vst3BypassEffect-" + effect.index
                                text: effect.effectBypassed ? "启用" : "旁路"
                                visible: effect.effectLoaded
                                enabled: !effect.effectUnloading
                                onClicked: page.bridge.setBypassed(effect.index, !effect.effectBypassed)
                            }
                            EffectButton {
                                objectName: "vst3MoveUp-" + effect.index
                                text: "上移"
                                flat: true
                                enabled: effect.index > 0 && !effect.effectUnloading
                                onClicked: effect.move(-1)
                            }
                            EffectButton {
                                objectName: "vst3MoveDown-" + effect.index
                                text: "下移"
                                flat: true
                                enabled: effect.index + 1 < page.bridge.effectCount && !effect.effectUnloading
                                onClicked: effect.move(1)
                            }
                            EffectButton {
                                objectName: "vst3UnloadEffect-" + effect.index
                                text: "卸载"
                                flat: true
                                visible: !effect.isPeq
                                enabled: !effect.effectUnloading
                                onClicked: page.bridge.unload(effect.index)
                            }
                        }
                    }
                }
            }
        }
        UiText {
            objectName: "vst3ActionStatus"
            Layout.fillWidth: true
            visible: text.length > 0
            text: page.bridge.status
            textFormat: Text.PlainText
            basePixelSize: 12
            wrapMode: Text.Wrap
            color: Theme.secondary
        }
    }

    SettingsCard {
        title: "效果链方案"
        objectName: "vst3PresetsCard"
        Layout.minimumWidth: 0
        Layout.preferredWidth: page.twoColumns ? (page.width - page.columnSpacing) * 0.39 : page.width
        Layout.alignment: Qt.AlignTop

        UiText {
            Layout.fillWidth: true
            text: page.bridge.activePreset.length ? "最近使用 · " + page.bridge.activePreset : "尚无已保存的方案"
            textFormat: Text.PlainText
            basePixelSize: 12
            wrapMode: Text.Wrap
            color: Theme.secondary
        }
        SettingsChoices {
            id: presets
            objectName: "vst3Presets"
            Layout.fillWidth: true
            Layout.minimumWidth: 0
            visible: presets.count > 0
            model: page.bridge.presetNames
            currentIndex: model.indexOf(page.chosenPreset || page.bridge.activePreset)
            placeholderText: "选择方案"
            Accessible.name: "已保存的效果链方案"
            onActivated: index => page.chosenPreset = model[index]
        }
        ShellButton {
            objectName: "vst3LoadPreset"
            text: "载入"
            visible: presets.count > 0
            enabled: presets.currentIndex >= 0
            onClicked: {
                page.bridge.restoreChain(presets.currentText)
                presetName.text = ""
            }
        }
        RowLayout {
            Layout.fillWidth: true
            EntryField {
                id: presetName
                objectName: "vst3PresetName"
                Layout.fillWidth: true
                Layout.minimumWidth: 0
                Layout.preferredHeight: Theme.controlHeight
                placeholderText: page.bridge.activePreset || "方案名称（默认）"
                Accessible.name: "保存效果链方案的名称"
                onAccepted: page.bridge.saveChain(text.trim() || page.bridge.activePreset)
            }
            ShellButton {
                objectName: "vst3SavePreset"
                text: "保存"
                onClicked: page.bridge.saveChain(presetName.text.trim() || page.bridge.activePreset)
            }
        }
    }

    FileDialog {
        id: filePicker
        title: "选择 VST3 插件文件"
        nameFilters: ["VST3 插件 (*.vst3)"]
        onAccepted: page.loadPlugin(selectedFile)
    }
    FolderDialog {
        id: folderPicker
        title: "选择 .vst3 插件目录"
        onAccepted: page.loadPlugin(selectedFolder)
    }
}
