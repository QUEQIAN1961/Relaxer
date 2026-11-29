import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import "../components"
import "../theme"

Item {
    id: page
    objectName: "peqPresetManager"
    required property real minimumSingleColumnWidth
    property string initialPresetId: ""
    readonly property var presets: equalizerBridge.presets
    property string selectedId: ""
    readonly property int selectedIndex: presets.findIndex(row => row.id === selectedId)
    readonly property var selected: presets[selectedIndex]
    property var draft: equalizerBridge.settings
    property string draftName: ""
    property int selectedBand: 0
    property int detailView: 0
    property var pendingAction: null
    readonly property bool dirty: !!selected &&
        (draftName !== selected.name || JSON.stringify(draft) !== JSON.stringify(selected.settings))
    readonly property var filterTypes: ["峰值", "低架", "高架", "高通", "低通", "陷波"]
    signal backRequested()

    function loadPreset(id) {
        const preset = presets.find(row => row.id === id) || presets[0]
        if (!preset)
            return
        selectedId = preset.id
        draftName = preset.name
        draft = JSON.parse(JSON.stringify(preset.settings))
        selectedBand = 0
    }

    function savePreset() {
        if (!equalizerBridge.updatePreset(selectedId, draftName, draft))
            return false
        const band = selectedBand
        loadPreset(selectedId)
        selectedBand = band
        return true
    }

    function confirmLeave(action) {
        if (!dirty)
            return true
        pendingAction = action
        unsavedDialog.open()
        return false
    }

    function finishLeaving(save) {
        if (save && !savePreset())
            return
        if (!save)
            loadPreset(selectedId)
        const action = pendingAction
        pendingAction = null
        unsavedDialog.close()
        if (action)
            Qt.callLater(action)
    }

    function selectPreset(id) {
        if (id === selectedId)
            return
        const action = function() { loadPreset(id) }
        if (confirmLeave(action))
            action()
    }

    function changeBand(index, values) {
        const bands = Array.from(draft.bands)
        bands[index] = Object.assign({}, bands[index], values)
        draft = Object.assign({}, draft, {bands: bands})
    }

    onVisibleChanged: if (visible) loadPreset(initialPresetId || selectedId)
    Component.onCompleted: loadPreset(initialPresetId)

    ColumnLayout {
        anchors.fill: parent
        anchors.leftMargin: Theme.pageMargin
        anchors.rightMargin: Theme.pageMargin
        anchors.topMargin: 28
        anchors.bottomMargin: 16
        spacing: 14

        AudioSettingsHeader {
            title: "管理预设"
            backButtonName: "peqPresetManagerBack"
            backText: "返回均衡器"
            onBackRequested: page.backRequested()
        }

        ScrollView {
            id: scroll
            objectName: "peqPresetManagerScroll"
            Layout.fillWidth: true
            Layout.fillHeight: true
            contentWidth: availableWidth
            contentHeight: content.implicitHeight
            clip: true
            ScrollBar.horizontal.policy: ScrollBar.AlwaysOff
            SmoothWheelHandler { flickable: scroll.contentItem as Flickable }

            GridLayout {
                id: content
                width: scroll.availableWidth
                readonly property bool twoColumns: width >= 1.8 * page.minimumSingleColumnWidth
                columns: twoColumns ? 2 : 1
                columnSpacing: 12
                rowSpacing: 12

                SettingsCard {
                    title: "预设列表"
                    Layout.minimumWidth: 0
                    Layout.preferredWidth: content.twoColumns ? (content.width - content.columnSpacing) * 0.34 : content.width
                    Layout.alignment: Qt.AlignTop

                    ListView {
                        id: presetList
                        objectName: "peqManagedPresets"
                        Layout.fillWidth: true
                        Layout.preferredHeight: Math.min(contentHeight, 5 * (Theme.controlHeight + spacing))
                        model: page.presets
                        currentIndex: page.selectedIndex
                        spacing: 4
                        clip: true
                        highlightMoveDuration: 0
                        boundsBehavior: Flickable.StopAtBounds
                        ScrollBar.vertical: ScrollBar { policy: ScrollBar.AsNeeded }

                        delegate: ItemDelegate {
                            id: presetRow
                            required property int index
                            required property var modelData
                            objectName: "peqManagedPreset-" + index
                            width: presetList.width - (presetList.contentHeight > presetList.height ? 10 : 0)
                            height: Theme.controlHeight
                            highlighted: page.selectedId === modelData.id
                            hoverEnabled: true
                            Accessible.name: modelData.name
                            Accessible.description: modelData.shown ? "在均衡器显示" : "在均衡器隐藏"
                            onClicked: page.selectPreset(modelData.id)
                            contentItem: RowLayout {
                                UiText {
                                    Layout.fillWidth: true
                                    Layout.minimumWidth: 0
                                    text: presetRow.modelData.name
                                    textFormat: Text.PlainText
                                    elide: Text.ElideRight
                                    basePixelSize: 14
                                }
                                UiText {
                                    visible: !presetRow.modelData.shown
                                    text: "已隐藏"
                                    basePixelSize: 12
                                    color: Theme.secondary
                                }
                            }
                            background: Rectangle {
                                radius: 8
                                color: presetRow.highlighted ? Theme.selected : presetRow.hovered ? Theme.hover : Theme.background
                                border.color: presetRow.highlighted || presetRow.activeFocus ? Theme.accent : Theme.border
                            }
                        }
                    }

                    Flow {
                        Layout.fillWidth: true
                        spacing: 6
                        ShellButton {
                            objectName: "peqMovePresetUp"
                            text: "上移"
                            enabled: page.selectedIndex > 0
                            onClicked: equalizerBridge.movePreset(page.selectedId, -1)
                        }
                        ShellButton {
                            objectName: "peqMovePresetDown"
                            text: "下移"
                            enabled: page.selectedIndex >= 0 && page.selectedIndex + 1 < page.presets.length
                            onClicked: equalizerBridge.movePreset(page.selectedId, 1)
                        }
                        ShellButton {
                            objectName: "peqTogglePresetShown"
                            text: page.selected && page.selected.shown ? "隐藏" : "显示"
                            enabled: !!page.selected
                            onClicked: equalizerBridge.setPresetShown(page.selectedId, !page.selected.shown)
                        }
                        ShellButton {
                            objectName: "peqDeleteManagedPreset"
                            text: "删除"
                            enabled: !!page.selected && page.presets.length > 4
                            onClicked: removeDialog.open()
                        }
                    }
                    UiText {
                        Layout.fillWidth: true
                        visible: page.presets.length <= 4
                        text: "至少保留 4 个预设"
                        basePixelSize: 12
                        color: Theme.secondary
                    }
                }

                ColumnLayout {
                    Layout.fillWidth: true
                    Layout.minimumWidth: 0
                    Layout.preferredWidth: content.twoColumns ? (content.width - content.columnSpacing) * 0.66 : content.width
                    Layout.alignment: Qt.AlignTop
                    spacing: 12

                    SettingsCard {
                        title: "预设详情"
                        headingActions: ShellButton {
                            objectName: "peqSaveManagedPreset"
                            text: "保存预设"
                            enabled: page.dirty
                            primary: page.dirty
                            onClicked: page.savePreset()
                        }
                        EntryField {
                            objectName: "peqManagedPresetName"
                            Layout.fillWidth: true
                            Layout.minimumWidth: 0
                            maximumLength: 40
                            text: page.draftName
                            Accessible.name: "预设名称"
                            onTextEdited: page.draftName = text
                            onAccepted: if (page.dirty) page.savePreset()
                        }
                        SettingsChoices {
                            objectName: "peqManagedDetailView"
                            Layout.fillWidth: true
                            maximumTileRows: 1
                            model: ["频响图", "频段数据"]
                            currentIndex: page.detailView
                            Accessible.name: "预设详情视图"
                            onActivated: index => page.detailView = index
                        }
                        EqualizerResponseChart {
                            id: response
                            visible: page.detailView === 0
                            controlPrefix: "preset"
                            bands: page.draft.bands
                            response: equalizerBridge.responseFor(page.draft, equalizerBridge.sampleRate)
                            selectedBand: page.selectedBand
                            onBandRequested: index => page.selectedBand = index
                            onPointMoved: (index, frequency, gain) => page.changeBand(index, page.draft.bands[index].type < 3
                                                                                     ? {frequency, gain} : {frequency})
                        }
                        ColumnLayout {
                            Layout.fillWidth: true
                            visible: page.detailView === 1
                            spacing: 6
                            Repeater {
                                model: page.draft.bands
                                delegate: ItemDelegate {
                                    id: bandRow
                                    required property int index
                                    required property var modelData
                                    objectName: "peqManagedBandData-" + index
                                    Layout.fillWidth: true
                                    Layout.minimumWidth: 0
                                    highlighted: page.selectedBand === index
                                    onClicked: page.selectedBand = index
                                    contentItem: UiText {
                                        text: {
                                            const band = bandRow.modelData
                                            return (bandRow.index + 1) + " · " + page.filterTypes[band.type] +
                                                " · " + Math.round(band.frequency) + " Hz" +
                                                (band.type < 3 ? " · " + Number(band.gain).toFixed(1) + " dB" : "") +
                                                " · Q " + Number(band.q).toFixed(2) + (band.enabled ? "" : " · 已关闭")
                                        }
                                        wrapMode: Text.Wrap
                                        basePixelSize: 13
                                    }
                                    background: Rectangle {
                                        radius: 8
                                        color: bandRow.highlighted ? Theme.selected : bandRow.hovered ? Theme.hover : Theme.background
                                    }
                                }
                            }
                        }
                        Flow {
                            Layout.fillWidth: true
                            spacing: 8
                            EqualizerValue {
                                objectName: "peqManagedPreamp"
                                width: Math.min(150, parent.width)
                                from: -240; to: 120; scaleFactor: 10; unit: " dB"
                                amount: page.draft.preamp
                                Accessible.name: "前级增益"
                                onEdited: value => page.draft = Object.assign({}, page.draft, {preamp: value})
                            }
                            ToggleButton {
                                text: "自动余量"
                                checked: page.draft.autoHeadroom
                                onClicked: page.draft = Object.assign({}, page.draft, {autoHeadroom: checked})
                            }
                        }
                        UiText {
                            Layout.fillWidth: true
                            text: "前级增益 · 预估衰减 " +
                                equalizerBridge.headroomFor(page.draft, equalizerBridge.sampleRate).toFixed(1) + " dB"
                            basePixelSize: 12
                            color: Theme.secondary
                            wrapMode: Text.Wrap
                        }
                    }

                    EqualizerBandEditor {
                        controlPrefix: "preset"
                        bands: page.draft.bands
                        bandColors: response.bandColors
                        selectedBand: page.selectedBand
                        onBandRequested: index => page.selectedBand = index
                        onBandEdited: (field, value) => page.changeBand(page.selectedBand, {[field]: value})
                    }

                    UiText {
                        Layout.fillWidth: true
                        visible: text.length > 0
                        text: equalizerBridge.status
                        textFormat: Text.PlainText
                        basePixelSize: 12
                        color: Theme.accent
                        wrapMode: Text.Wrap
                    }
                }
            }
        }
    }

    ConfirmDialog {
        id: removeDialog
        objectName: "peqDeletePresetDialog"
        parent: page.Overlay.overlay
        anchors.centerIn: parent
        width: Math.min(420, parent ? parent.width - 24 : 420)
        title: "删除预设"
        modal: true
        standardButtons: Dialog.Ok | Dialog.Cancel
        contentItem: UiText {
            text: page.selected ? "删除“" + page.selected.name + "”？" : ""
            textFormat: Text.PlainText
            wrapMode: Text.Wrap
        }
        onAccepted: {
            const index = page.selectedIndex
            if (equalizerBridge.removePreset(page.selectedId))
                page.loadPreset(page.presets[Math.min(index, page.presets.length - 1)].id)
        }
    }

    ConfirmDialog {
        id: unsavedDialog
        parent: page.Overlay.overlay
        anchors.centerIn: parent
        width: Math.min(480, parent ? parent.width - 24 : 480)
        title: "预设更改尚未保存"
        modal: true
        closePolicy: Popup.NoAutoClose
        contentItem: UiText {
            text: equalizerBridge.status || "保存当前预设的修改后继续？"
            textFormat: Text.PlainText
            wrapMode: Text.Wrap
        }
        footer: RowLayout {
            ShellButton { text: "继续编辑"; onClicked: { page.pendingAction = null; unsavedDialog.close() } }
            Item { Layout.fillWidth: true }
            ShellButton { text: "放弃"; onClicked: page.finishLeaving(false) }
            ShellButton { text: "保存"; primary: true; onClicked: page.finishLeaving(true) }
        }
    }
}
