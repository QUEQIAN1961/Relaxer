import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Window
import "../components"
import "../theme"
Item {
    id:panel;objectName:"parametricEqualizerPage"
    property string backText:"返回设置"
    required property real minimumSingleColumnWidth
    signal backRequested()
    signal presetManagerRequested(string presetId)
    function prepareToLeave(){if(songSearchControl)songSearchControl.close();panel.forceActiveFocus()}
    function requestBack(){prepareToLeave();backRequested()}
    property Item backdropSource:panel
    onVisibleChanged: {
        if (!visible) {
            if (songSearchControl)
                songSearchControl.close()
            creatingPreset = false
        }
    }
    property int selectedBand:0
    property string chosenPresetId: ""
    property string viewedPresetId: ""
    property bool creatingPreset: false
    readonly property int targetIndex: equalizerBridge.targets.findIndex(row => row.key === equalizerBridge.targetKey)
    readonly property var scope: equalizerBridge.target
    readonly property string scopeDescription: equalizerBridge.targetKey === "global" ? "全局默认"
        : scope.configured ? "独立配置" : "继承自 " + scope.inheritedName
    readonly property string targetKey: equalizerBridge.targetKey
    readonly property var presets: equalizerBridge.presets
    readonly property var shownPresets: presets.filter(row => row.shown)
    readonly property var viewedPreset: presets.find(row => row.id === viewedPresetId)
    readonly property var appliedPreset: presets.find(row => row.id === equalizerBridge.appliedPresetId)
    readonly property string selectedPresetId: viewedPreset ? viewedPreset.id : appliedPreset ? appliedPreset.id : chosenPresetId
    readonly property int presetIndex: presets.findIndex(row => row.id === selectedPresetId)
    readonly property var config: viewedPreset ? viewedPreset.settings : equalizerBridge.settings
    readonly property var chartResponse: viewedPreset ? equalizerBridge.responseFor(config, equalizerBridge.sampleRate) : equalizerBridge.response
    readonly property real headroom: viewedPreset ? equalizerBridge.headroomFor(config, equalizerBridge.sampleRate) : equalizerBridge.headroom
    onTargetKeyChanged: {
        chosenPresetId = ""
        viewedPresetId = ""
    }

    function viewPreset(id) {
        chosenPresetId = id
        viewedPresetId = id === equalizerBridge.appliedPresetId ? "" : id
    }

    function cancelPresetCreation() {
        if (!creatingPreset)
            return false
        equalizerBridge.presetDraft = ""
        creatingPreset = false
        return true
    }

    function commitPreset() {
        if (!creatingPreset) {
            if (presetIndex >= 0 && equalizerBridge.usePreset(selectedPresetId))
                viewedPresetId = ""
            return
        }
        const name = equalizerBridge.presetDraft.trim()
        if (!name.length || !equalizerBridge.savePreset(name))
            return
        chosenPresetId = equalizerBridge.appliedPresetId
        viewedPresetId = ""
        creatingPreset = false
        revealCustomPreset.restart()
    }

    Timer {
        id: revealCustomPreset
        interval: 64
        onTriggered: {
            const view = scroll.contentItem
            if (!view || !customPresetRow.visible)
                return
            const rowBottom = customPresetRow.mapToItem(view, 0, customPresetRow.height).y
            if (rowBottom > view.height)
                view.contentY = Math.min(view.contentY + rowBottom - view.height + 8,
                                        view.originY + view.contentHeight - view.height)
        }
    }
    ColumnLayout {
        anchors.fill: parent
        anchors.leftMargin: Theme.pageMargin
        anchors.rightMargin: Theme.pageMargin
        anchors.topMargin: 28
        anchors.bottomMargin: 16
        spacing: 14

        AudioSettingsHeader {
            id: equalizerHeader
            title: "参数均衡器"
            headingName: "equalizerHeading"
            backButtonName: "equalizerBack"
            backText: panel.backText
            wrapActions: true
            onBackRequested: panel.requestBack()
            EqualizerSongSearch {
                id: songSearchControl
                objectName: "peqSongSearchControl"
                Layout.preferredWidth: 36
                Layout.minimumWidth: 36
                Layout.maximumWidth: 36
                Layout.preferredHeight: Theme.controlHeight
                backdrop: panel.backdropSource
                headingFont: equalizerHeader.headingFont
                onSongSelected: panel.forceActiveFocus()
            }
            ToolButton {
                id: helpButton
                objectName: "peqHelp"
                Layout.preferredWidth: 24
                Layout.preferredHeight: 24
                text: "?"
                font.pixelSize: 14
                hoverEnabled: true
                focusPolicy: Qt.TabFocus
                Accessible.name: "均衡器使用说明"
                onClicked: helpDialog.open()
                background: Rectangle {
                    radius: 12
                    color: Theme.hover
                    border.color: helpButton.activeFocus ? Theme.accent : Theme.border
                }
                HintBubble { visible: helpButton.hovered; text: "均衡器使用说明" }
            }
            ShellButton {
                objectName: "peqSaveChanges"
                text: equalizerBridge.unsavedChanges ? "保存配置 *" : "保存配置"
                primary: equalizerBridge.unsavedChanges
                onClicked: {
                    panel.prepareToLeave()
                    equalizerBridge.saveChanges()
                }
            }
        }

        ScrollView {
            id: scroll
            objectName: "peqSettingsScroll"
            Layout.fillWidth: true
            Layout.fillHeight: true
            contentWidth: availableWidth
            contentHeight: body.implicitHeight
            clip: true
            ScrollBar.horizontal.policy: ScrollBar.AlwaysOff
            SmoothWheelHandler { flickable: scroll.contentItem as Flickable }

            GridLayout {
                id: body
                objectName: "peqSettingsLayout"
                readonly property bool twoColumns: width >= 1.8 * panel.minimumSingleColumnWidth
                width: scroll.availableWidth
                columns: twoColumns ? 2 : 1
                uniformCellWidths: true
                columnSpacing: 12
                rowSpacing: 12

                SettingsCard {
                    title: "适配范围"
                    objectName: "peqScopeCard"
                    Layout.minimumWidth: 0
                    Layout.fillHeight: body.twoColumns
                    Layout.alignment: Qt.AlignTop
                    headingActions: Item {
                        implicitWidth: scopeAction.visible ? scopeAction.implicitWidth : 0
                        implicitHeight: Theme.controlHeight
                        ShellButton {
                            id: scopeAction
                            objectName: panel.scope.configured ? "peqInherit" : "peqCreateOverride"
                            anchors.right: parent.right
                            text: panel.scope.configured ? "恢复继承" : "独立配置"
                            flat: true
                            visible: panel.targetKey !== "global"
                            enabled: !panel.viewedPreset
                            onClicked: {
                                if (panel.scope.configured)
                                    equalizerBridge.removeOverride()
                                else
                                    equalizerBridge.createOverride()
                            }
                        }
                    }

                    RowLayout {
                        Layout.fillWidth: true
                        spacing: 6
                        SettingsChoices {
                            id: targetChoice
                            objectName: "peqTarget"
                            Layout.fillWidth: true
                            Layout.minimumWidth: 0
                            maximumTileRows: body.twoColumns ? 1 : 2
                            model: equalizerBridge.targets
                            textRole: "name"
                            Accessible.name: "适配对象"
                            Accessible.description: panel.scopeDescription
                            currentIndex: panel.targetIndex
                            onActivated: index => equalizerBridge.selectTarget(model[index].key)
                        }
                        IconButton {
                            objectName: "peqCurrentSong"
                            Layout.preferredWidth: 32
                            Layout.preferredHeight: Theme.controlHeight
                            text: "当前歌曲"
                            symbol: "music"
                            tip: "编辑当前歌曲的适配"
                            showTooltip: true
                            visible: equalizerBridge.currentSongKey.length > 0
                            onClicked: equalizerBridge.selectTarget(equalizerBridge.currentSongKey)
                        }
                    }
                    UiText {
                        id: activeSummary
                        objectName: "peqActiveScope"
                        Layout.fillWidth: true
                        Layout.minimumWidth: 0
                        Layout.preferredHeight: Theme.controlHeight
                        verticalAlignment: Text.AlignVCenter
                        text: {
                            const active = equalizerBridge.active
                            return panel.scopeDescription + (active.trackTitle.length
                                ? " · 当前播放 " + active.trackTitle + " / " + (active.presetName || active.name)
                                  + (active.enabled ? "" : " · 旁路") : "")
                        }
                        textFormat: Text.PlainText
                        basePixelSize: 12
                        color: Theme.secondary
                        elide: Text.ElideRight
                        HoverHandler { id: summaryHover }
                        HintBubble { visible: summaryHover.hovered; text: activeSummary.text }
                    }
                }

                SettingsCard {
                    title: "预设"
                    objectName: "peqPresetCard"
                    Layout.minimumWidth: 0
                    Layout.fillHeight: body.twoColumns
                    Layout.alignment: Qt.AlignTop
                    fillHeadingActions: true

                    headingActions: Item {
                        id: presetToolbar
                        objectName: "peqPresetToolbar"
                        implicitHeight: Theme.controlHeight

                        ShellButton {
                            id: presetAction
                            objectName: "peqApplyPreset"
                            anchors.right: parent.right
                            anchors.verticalCenter: parent.verticalCenter
                            text: panel.creatingPreset ? "保存并应用" : "应用"
                            enabled: panel.creatingPreset ? equalizerBridge.presetDraft.trim().length > 0 : panel.presetIndex >= 0
                            primary: panel.creatingPreset && enabled
                            onClicked: panel.commitPreset()
                        }
                        Item {
                            id: draftControl
                            readonly property real availableWidth: Math.max(0, presetToolbar.width - presetAction.width - 8)
                            property real reveal: panel.creatingPreset ? 1 : 0
                            anchors.right: presetAction.left
                            anchors.rightMargin: 8
                            anchors.verticalCenter: parent.verticalCenter
                            width: Math.min(availableWidth, newPreset.implicitWidth + (availableWidth - newPreset.implicitWidth) * reveal)
                            height: Theme.controlHeight
                            clip: true
                            onRevealChanged: {
                                if (reveal === 1 && panel.creatingPreset)
                                    Qt.callLater(function() {
                                        if (panel.creatingPreset)
                                            presetName.forceActiveFocus()
                                    })
                            }
                            Behavior on reveal {
                                NumberAnimation {
                                    duration: settingsBridge.values.reduceMotion ? 0 : 220
                                    easing.type: Easing.OutCubic
                                }
                            }

                            ShellButton {
                                id: newPreset
                                objectName: "peqNewPreset"
                                anchors.fill: parent
                                text: "新建预设"
                                visible: draftControl.reveal < 1
                                opacity: 1 - draftControl.reveal
                                enabled: !panel.creatingPreset
                                    onClicked: {
                                        panel.viewedPresetId = ""
                                        panel.creatingPreset = true
                                    }
                            }
                            EntryField {
                                id: presetName
                                objectName: "peqPresetName"
                                anchors.fill: parent
                                visible: panel.creatingPreset || draftControl.reveal > 0
                                enabled: panel.creatingPreset
                                focus: panel.creatingPreset
                                opacity: draftControl.reveal
                                rightPadding: 34
                                placeholderText: "预设名称"
                                maximumLength: 40
                                Accessible.name: "自定义预设名称"
                                text: equalizerBridge.presetDraft
                                onTextEdited: equalizerBridge.presetDraft = text
                                onAccepted: panel.commitPreset()
                            }
                            IconButton {
                                objectName: "peqCancelNewPreset"
                                anchors.right: parent.right
                                anchors.rightMargin: 2
                                anchors.verticalCenter: parent.verticalCenter
                                width: 30
                                height: 30
                                visible: panel.creatingPreset && draftControl.reveal > 0.65
                                symbol: "close"
                                tip: "取消新建"
                                showTooltip: true
                                onClicked: panel.cancelPresetCreation()
                            }
                        }
                    }

                    SettingsChoices {
                        objectName: "peqBuiltinPresets"
                        Layout.fillWidth: true
                        Layout.minimumWidth: 0
                        maximumTileRows: 1
                        tilePadding: 4
                        model: panel.shownPresets.slice(0, 4)
                        textRole: "name"
                        currentIndex: model.findIndex(row => row.id === panel.selectedPresetId)
                        placeholderText: model.length ? "选择预设" : "可在管理预设中开启显示"
                        Accessible.name: "前四个显示的预设"
                        enabled: count > 0 && !panel.creatingPreset
                        onActivated: index => panel.viewPreset(model[index].id)
                    }
                    RowLayout {
                        id: customPresetRow
                        objectName: "peqCustomPresetRow"
                        Layout.fillWidth: true
                        Layout.preferredHeight: Theme.controlHeight
                        visible: body.twoColumns || customPresets.count > 0
                        SettingsChoices {
                            id: customPresets
                            objectName: "peqCustomPresets"
                            Layout.fillWidth: true
                            Layout.minimumWidth: 0
                            maximumTileRows: 1
                            visible: count > 0
                            model: panel.shownPresets.slice(4)
                            textRole: "name"
                            currentIndex: model.findIndex(row => row.id === panel.selectedPresetId)
                            placeholderText: "选择其他预设"
                            Accessible.name: "其他显示的预设"
                            enabled: !panel.creatingPreset
                            onActivated: index => panel.viewPreset(model[index].id)
                        }
                        UiText {
                            Layout.fillWidth: true
                            visible: !customPresets.count
                            text: panel.appliedPreset ? "当前配置 · " + panel.appliedPreset.name : "当前配置 · 自定参数"
                            textFormat: Text.PlainText
                            basePixelSize: 12
                            color: Theme.secondary
                            elide: Text.ElideRight
                        }
                    }
                }

                UiText {
                    objectName: "peqStatus"
                    Layout.columnSpan: body.columns
                    Layout.minimumWidth: 0
                    Layout.fillWidth: true
                    visible: text.length > 0
                    text: equalizerBridge.status
                    textFormat: Text.PlainText
                    wrapMode: Text.Wrap
                    color: Theme.accent
                    basePixelSize: 12
                }
                SettingsCard {
                    title: "频率响应"
                    objectName: "peqChartCard"
                    Layout.columnSpan: body.columns
                    Layout.minimumWidth: 0
                    Layout.alignment: Qt.AlignTop
                    headingActions: RowLayout {
                        spacing: 6
                        ToggleButton {
                            objectName: "peqEnabled"
                            enabled: equalizerBridge.mediaAvailable && !panel.viewedPreset
                            text: panel.config.enabled ? "已启用" : "已旁路"
                            checked: panel.config.enabled
                            Accessible.name: "均衡器启用状态"
                            onClicked: equalizerBridge.setOption("enabled", checked)
                        }
                        IconButton {
                            objectName: "peqReset"
                            Layout.preferredWidth: 30
                            Layout.preferredHeight: Theme.controlHeight
                            text: "恢复平直"
                            symbol: "refresh"
                            tip: "恢复此配置为平直"
                            showTooltip: true
                            enabled: !panel.viewedPreset
                            onClicked: equalizerBridge.reset()
                        }
                    }

                    EqualizerResponseChart {
                        id: responseChart
                        bands: panel.config.bands
                        response: panel.chartResponse
                        selectedBand: panel.selectedBand
                        editable: !panel.viewedPreset
                        onBandRequested: index => panel.selectedBand = index
                        onPointMoved: (index, frequency, gain) => equalizerBridge.setBandPoint(index, frequency, gain)
                    }
                    RowLayout {
                        Layout.fillWidth: true
                        UiText {
                            objectName: "peqPresentation"
                            Layout.fillWidth: true
                            Layout.minimumWidth: 0
                            text: panel.viewedPreset ? "查看 · " + panel.viewedPreset.name
                                : panel.appliedPreset ? "当前配置 · " + panel.appliedPreset.name : "当前配置 · 自定参数"
                            textFormat: Text.PlainText
                            basePixelSize: 12
                            color: Theme.secondary
                            elide: Text.ElideRight
                        }
                        ShellButton {
                            objectName: "peqReturnToCurrent"
                            text: "回到当前"
                            flat: true
                            visible: !!panel.viewedPreset
                            onClicked: { panel.viewedPresetId = ""; panel.chosenPresetId = "" }
                        }
                        UiText {
                            text: (equalizerBridge.sampleRate / 1000).toFixed(1) + " kHz"
                            basePixelSize: 12
                            color: Theme.secondary
                        }
                    }
                }

                EqualizerBandEditor {
                    Layout.fillHeight: body.twoColumns
                    bands: panel.config.bands
                    bandColors: responseChart.bandColors
                    selectedBand: panel.selectedBand
                    editable: !panel.viewedPreset
                    onBandRequested: index => panel.selectedBand = index
                    onBandEdited: (field, value) => equalizerBridge.setBand(panel.selectedBand, field, value)
                }

                ColumnLayout {
                    Layout.fillWidth: true
                    Layout.fillHeight: body.twoColumns
                    Layout.minimumWidth: 0
                    Layout.alignment: Qt.AlignTop
                    spacing: body.rowSpacing

                    SettingsCard {
                        title: "前级与余量"
                        objectName: "peqOutputCard"
                        Layout.minimumWidth: 0
                        Layout.fillHeight: body.twoColumns
                        headingActions: ToggleButton {
                            objectName: "peqAutoHeadroom"
                            text: "自动余量"
                            checked: panel.config.autoHeadroom
                            enabled: !panel.viewedPreset
                            onClicked: equalizerBridge.setOption("autoHeadroom", checked)
                        }
                        RowLayout {
                            Layout.fillWidth: true
                            UiText { text: "前级增益"; basePixelSize: 12; color: Theme.secondary }
                            EqualizerValue {
                                objectName: "peqPreamp"
                                Layout.fillWidth: true
                                Layout.minimumWidth: 0
                                Layout.maximumWidth: Math.round(180 * Theme.fontScale)
                                from: -240; to: 120; scaleFactor: 10; amount: panel.config.preamp; unit: " dB"
                                Accessible.name: "整套配置的前级增益，分贝"
                                enabled: !panel.viewedPreset
                                readOnly: !!panel.viewedPreset
                                onEdited: amount => equalizerBridge.setOption("preamp", amount)
                            }
                            Item { Layout.fillWidth: true }
                        }
                        UiText {
                            objectName: "peqHeadroomHint"
                            Layout.fillWidth: true
                            visible: panel.config.autoHeadroom
                            text: "预估衰减 " + panel.headroom.toFixed(1) + " dB"
                            basePixelSize: 12
                            color: Theme.secondary
                            wrapMode: Text.Wrap
                        }
                    }

                    SettingsCard {
                        objectName: "peqPresetManagementCard"
                        title: "管理预设"
                        Layout.minimumWidth: 0
                        headingActions: ShellButton {
                            objectName: "peqOpenPresetManager"
                            text: "打开"
                            Accessible.name: "打开预设管理"
                            onClicked: panel.presetManagerRequested(panel.selectedPresetId)
                        }
                    }
                }
            }
        }
    }

    ConfirmDialog {
        id: helpDialog
        objectName: "peqHelpDialog"
        parent: panel.Overlay.overlay
        anchors.centerIn: parent
        width: Math.min(540, parent ? parent.width - 24 : 540)
        height: Math.min(implicitHeight, parent ? parent.height - 24 : implicitHeight)
        title: "均衡器使用说明"
        modal: true
        standardButtons: Dialog.Close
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
                objectName: "peqHelpText"
                width: helpScroll.availableWidth
                basePixelSize: 14
                wrapMode: Text.Wrap
                text: "浅灰横线是 0 dB，彩色曲线展示各频段合成后的响应。前级和自动余量另外作用于整体增益。拖动节点可以调整频率与增益。Q 值越大，影响范围越窄。\n\n适配优先级为歌曲、播放来源歌单、发现平台、全局。可以建立独立配置或恢复继承。独立配置旁路时也保留优先级。歌曲搜索支持歌曲、歌手和专辑，也可检索固定云端歌单中已加载或已缓存的歌曲。\n\n点选预设查看曲线和参数，点击“应用”后试听。点击“保存配置”可持久保存当前适配。自动余量按预估的响应峰值衰减。"
            }
            SmoothWheelHandler { flickable: helpScroll.contentItem as Flickable }
        }
    }
}
