import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Dialogs
import "../components"
import "../theme"

Item {
    id: page
    objectName: "appearancePage"
    signal backRequested()
    signal leaveRejected()
    readonly property bool compactEditor: width < 620
    property string imageKey: "sourceLeft"
    property string renameId: ""
    property string removeId: ""
    Layout.fillWidth: true
    Layout.fillHeight: true
    Layout.minimumWidth: 0
    Layout.minimumHeight: 0

    function requestBack() {
        if (settingsBridge.appearanceDirty) unsaved.open()
        else { settingsBridge.discardAppearance(); backRequested() }
    }
    function confirmLeave() {
        if (settingsBridge.appearanceDirty) { unsaved.open(); return false }
        settingsBridge.discardAppearance()
        return true
    }
    function chooseColor(key) {
        settingsBridge.chooseAppearanceColor(key, page.Window.window)
    }
    function chooseImage(key) { imageKey = key; imagePicker.open() }
    property bool initialized: false
    property bool retainDraftWhenHidden:false
    Component.onCompleted: initialized = true
    onVisibleChanged: if (initialized && !visible && !retainDraftWhenHidden) settingsBridge.discardAppearance()

    component EditorSwatch: ColorSwatch {
        showColorValue: !page.compactEditor
        leftPadding: page.compactEditor ? 6 : 15
        rightPadding: leftPadding
    }
    component ModeButton: ShellButton {
        required property int mode
        objectName: "appearanceMode" + mode
        Layout.fillWidth: true
        Layout.minimumWidth: implicitWidth
        implicitWidth: contentItem.implicitWidth + leftPadding + rightPadding
        leftPadding: page.compactEditor ? 8 : 15
        rightPadding: leftPadding
        primary: settingsBridge.appearanceMode === mode
        onClicked: settingsBridge.setAppearanceMode(mode)
    }
    component HistoryAction: ShellButton {
        implicitWidth: contentItem.implicitWidth + leftPadding + rightPadding
        leftPadding: page.compactEditor ? 8 : 15
        rightPadding: leftPadding
    }
    component HistoryPreview: RowLayout {
        id: preview
        required property var colors
        property string label: ""
        property bool imageMode: false
        property bool single: false
        spacing: page.compactEditor ? 4 : 6
        Layout.alignment: Qt.AlignRight | Qt.AlignVCenter
        UiText {
            visible: preview.label.length > 0
            text: preview.label
            basePixelSize: 12
            horizontalAlignment: Text.AlignRight
            color: Theme.secondary
        }
        Image {
            visible: preview.imageMode
            source: visible ? preview.colors.leftImageUrl || "" : ""
            sourceSize: Qt.size(128, 84)
            Layout.preferredWidth: page.compactEditor ? (preview.single ? 58 : 38) : (preview.single ? 92 : 64)
            Layout.preferredHeight: preview.single ? 58 : 30
            fillMode: Image.PreserveAspectCrop
            asynchronous: true
        }
        Repeater {
            model: ["left", "right", "accent"]
            delegate: Rectangle {
                required property string modelData
                Layout.preferredWidth: page.compactEditor ? 14 : 22
                Layout.preferredHeight: preview.single ? 48 : 26
                color: preview.colors[modelData] || "#ffffff"
                border.color: Theme.border
                radius: 4
            }
        }
    }

    ColumnLayout {
      anchors.fill: parent
      anchors.leftMargin: page.compactEditor ? Theme.pageMargin : 34
      anchors.rightMargin: anchors.leftMargin
      anchors.topMargin: 28; anchors.bottomMargin: 16; spacing: page.compactEditor ? 10 : 18
      GridLayout {
        objectName: "appearanceToolbar"
        Layout.fillWidth: true
        columns: page.compactEditor ? 1 : 2
        columnSpacing: 8; rowSpacing: 8
        RowLayout {
            Layout.fillWidth: true; spacing: 8
            ShellButton { objectName: "appearanceBack"; text: "返回设置"; font.pixelSize: 14; onClicked: page.requestBack() }
            UiText { Layout.fillWidth: true; Layout.minimumWidth: 0; text: "自定义外观"; color: Theme.text; basePixelSize: 23; font.weight: Font.DemiBold; elide: Text.ElideRight }
        }
        RowLayout {
            objectName: "appearanceToolbarActions"
            Layout.minimumWidth: implicitWidth
            Layout.alignment: Qt.AlignRight | Qt.AlignVCenter
            spacing: 8
            ShellButton { objectName: "appearanceNewSave"; text: "新建并保存"; font.pixelSize: 14; visible: settingsBridge.appearanceMode >= 3; onClicked: if (settingsBridge.saveAppearance(false)) page.backRequested() }
            ShellButton { objectName: "appearanceOverwriteSave"; text: "覆盖并保存"; font.pixelSize: 14; visible: settingsBridge.appearanceMode >= 3; enabled: settingsBridge.activeAppearanceId.length > 0; onClicked: if (settingsBridge.saveAppearance(true)) page.backRequested() }
            ShellButton { objectName: "appearanceSavePreset"; text: "保存并退出"; font.pixelSize: 14; visible: settingsBridge.appearanceMode < 3; onClicked: if (settingsBridge.saveAppearance(false)) page.backRequested() }
            ShellButton { objectName: "appearanceReset"; text: "恢复默认配色"; font.pixelSize: 14; onClicked: settingsBridge.resetAppearance() }
        }
      }
      GridLayout {
        objectName: "appearanceModes"
        Layout.fillWidth: true
        columns: page.compactEditor ? 1 : 2
        columnSpacing: 18; rowSpacing: 6
        RowLayout {
            Layout.fillWidth: true; Layout.preferredWidth: 3
            spacing: page.compactEditor ? 8 : 18
            ModeButton { mode: 0; text: "浅色" }
            ModeButton { mode: 1; text: "深色" }
            ModeButton { mode: 2; text: "跟随系统" }
        }
        RowLayout {
            Layout.fillWidth: true; Layout.preferredWidth: 2
            spacing: page.compactEditor ? 8 : 18
            ModeButton { mode: 3; text: "调色盘" }
            ModeButton { mode: 4; text: "图片" }
        }
      }
    ScrollView {
        id: scroll
        objectName: "appearanceScroll"
        SmoothWheelHandler { flickable: scroll.contentItem as Flickable }
        Layout.fillWidth: true
        Layout.fillHeight: true
        contentWidth: availableWidth
        clip: true
        ColumnLayout {
            width: scroll.availableWidth
            spacing: 16
            ColumnLayout {
                visible: settingsBridge.appearanceMode >= 3
                Layout.fillWidth: true
                spacing: 14
                RowLayout {
                    objectName: "appearanceSystemVariants"
                    Layout.fillWidth: true
                    spacing: 8
                    ToggleButton {
                        objectName: "appearanceFollowSystem"
                        text: "跟随系统"
                        checked: settingsBridge.appearanceDraft.followSystem
                        onClicked: settingsBridge.setAppearanceFollowsSystem(checked)
                    }
                    ShellButton {
                        objectName: "appearanceEditLight"
                        text: "浅色"
                        enabled: settingsBridge.appearanceDraft.followSystem
                        primary: enabled && !settingsBridge.appearanceDraft.editingDark
                        Accessible.role: Accessible.RadioButton
                        Accessible.checkable: true
                        Accessible.checked: primary
                        onClicked: settingsBridge.selectAppearanceScheme(false)
                    }
                    ShellButton {
                        objectName: "appearanceEditDark"
                        text: "深色"
                        enabled: settingsBridge.appearanceDraft.followSystem
                        primary: enabled && settingsBridge.appearanceDraft.editingDark
                        Accessible.role: Accessible.RadioButton
                        Accessible.checkable: true
                        Accessible.checked: primary
                        onClicked: settingsBridge.selectAppearanceScheme(true)
                    }
                    Item { Layout.fillWidth: true; Layout.minimumWidth: 0 }
                }
                RowLayout {
                    Layout.fillWidth: true
                    spacing: 8
                    Repeater {
                        model: [{key:"left",name:"左侧底色"},{key:"right",name:"右侧底色"},{key:"accent",name:"主题色"}]
                        delegate: EditorSwatch {
                            required property var modelData
                            objectName: "appearanceColor-" + modelData.key
                            caption: modelData.name; swatchColor: settingsBridge.appearanceDraft[modelData.key] || "#ffffff"
                            onClicked: page.chooseColor(modelData.key)
                        }
                    }
                }
                GridLayout {
                    Layout.fillWidth: true
                    columns: page.compactEditor ? 3 : 4
                    columnSpacing: 8; rowSpacing: 6
                    ToggleButton {
                        objectName: "appearanceCustomText"
                        Layout.columnSpan: page.compactEditor ? 3 : 1
                        Layout.preferredWidth: page.compactEditor ? implicitWidth : 206
                        text: "自定义文字颜色"; checked: !!settingsBridge.appearanceDraft.customText
                        onClicked: settingsBridge.editAppearance("customText", checked)
                    }
                    Repeater {
                        model: [{key:"leftInk",name:"左侧文字",effective:"sideText"},{key:"rightInk",name:"右侧主要文字",effective:"text"},{key:"muted",name:"右侧小字",effective:"secondary"}]
                        delegate: EditorSwatch {
                            required property var modelData
                            objectName: "appearanceColor-" + modelData.key
                            enabled: !!settingsBridge.appearanceDraft.customText
                            caption: modelData.name
                            swatchColor: (enabled ? settingsBridge.appearanceDraft[modelData.key] : settingsBridge.palette[modelData.effective]) || "#ffffff"
                            onClicked: page.chooseColor(modelData.key)
                        }
                    }
                }
                GridLayout {
                    Layout.fillWidth: true
                    columns: page.compactEditor ? 2 : 3
                    columnSpacing: 8; rowSpacing: 6
                    ToggleButton {
                        objectName: "appearanceCustomProgressColors"
                        Layout.columnSpan: page.compactEditor ? 2 : 1
                        Layout.preferredWidth: page.compactEditor ? implicitWidth : 206
                        text: "自定义进度条颜色"
                        checked: !!settingsBridge.appearanceDraft.customProgressColors
                        onClicked: settingsBridge.editAppearance("customProgressColors", checked)
                    }
                    Repeater {
                        model: [{key:"progressFill",name:"已填充与滑块"},{key:"progressTrack",name:"未填充"}]
                        delegate: EditorSwatch {
                            required property var modelData
                            objectName: "appearanceColor-" + modelData.key
                            enabled: !!settingsBridge.appearanceDraft.customProgressColors
                            caption: modelData.name
                            swatchColor: settingsBridge.appearanceDraft[settingsBridge.appearanceDraft.customProgressColors ? modelData.key : modelData.key === "progressFill" ? "recommendedProgressFill" : "recommendedProgressTrack"] || "#ffffff"
                            onClicked: page.chooseColor(modelData.key)
                        }
                    }
                }
                UiText { Layout.fillWidth: true; text: "同时用于歌曲进度条和音量条；未勾选时使用推荐颜色。"; wrapMode: Text.Wrap; color: Theme.secondary; basePixelSize: 14 }
                RowLayout {
                    Layout.fillWidth: true; spacing: 8
                    ToggleButton {
                        objectName: "appearanceCustomFooter"
                        Layout.preferredWidth: page.compactEditor ? implicitWidth : 206
                        text: "自定义底栏颜色"
                        checked: !!settingsBridge.appearanceDraft.customFooter
                        onClicked: settingsBridge.editAppearance("customFooter", checked)
                    }
                    EditorSwatch {
                        objectName: "appearanceColor-footer"
                        enabled: !!settingsBridge.appearanceDraft.customFooter
                        caption: "底栏颜色"
                        swatchColor: (enabled ? settingsBridge.appearanceDraft.footer : settingsBridge.palette.footer) || "#ffffff"
                        onClicked: page.chooseColor("footer")
                    }
                }
                Flow {
                    objectName: "appearanceImageOptions"
                    Layout.fillWidth: true; spacing: 12
                    ToggleButton {
                        visible: settingsBridge.appearanceMode === 4
                        objectName: "appearanceShareLR"
                        text: "左右同一张（连续铺图）"
                        checked: !!settingsBridge.appearanceDraft.shareLR
                        onClicked: settingsBridge.editAppearance("shareLR", checked)
                    }
                    ToggleButton {
                        visible: settingsBridge.appearanceMode === 4
                        objectName: "appearanceShareFooter"
                        text: "底栏与页面共用图片（连续铺图）"
                        checked: !!settingsBridge.appearanceDraft.shareFooter
                        onClicked: settingsBridge.editAppearance("shareFooter", checked)
                    }
                }
                ColumnLayout {
                    Layout.fillWidth: true
                    visible: settingsBridge.appearanceMode === 4
                    spacing: 12
                    Repeater {
                        model: [
                            {key: "sourceLeft", name: "左侧图片"},
                            {key: "sourceRight", name: "右侧图片"},
                            {key: "sourceFooter", name: "底栏图片"}
                        ]
                        delegate: GridLayout {
                            required property var modelData
                            Layout.fillWidth: true
                            columns: page.compactEditor ? 2 : 3
                            columnSpacing: 8; rowSpacing: 6
                            visible: !(modelData.key === "sourceRight" && settingsBridge.appearanceDraft.shareLR)
                                && !(modelData.key === "sourceFooter" && settingsBridge.appearanceDraft.shareFooter)
                            UiText {
                                text: modelData.name
                                Layout.row: 0; Layout.column: 0
                                Layout.fillWidth: page.compactEditor
                                Layout.preferredWidth: page.compactEditor ? implicitWidth : 72
                                color: Theme.secondary
                            }
                            EntryField {
                                objectName: "appearanceImagePath-" + modelData.key
                                Layout.row: page.compactEditor ? 1 : 0
                                Layout.column: page.compactEditor ? 0 : 1
                                Layout.columnSpan: page.compactEditor ? 2 : 1
                                Layout.fillWidth: true; Layout.minimumWidth: 0
                                readOnly: true; selectByMouse: true
                                text: settingsBridge.appearanceDraft[modelData.key] || ""
                                placeholderText: "请选择背景图片"
                            }
                            ShellButton {
                                objectName: "appearanceChooseImage-" + modelData.key
                                Layout.row: 0; Layout.column: page.compactEditor ? 1 : 2
                                text: "选择图片"
                                onClicked: page.chooseImage(modelData.key)
                            }
                        }
                    }
                }
                GridLayout {
                    objectName: "appearanceBlurGrid"
                    Layout.fillWidth: true; columns: page.compactEditor ? 1 : 2; columnSpacing: 20; rowSpacing: 14
                    Repeater {
                        model: [{key:"blurLeft",name:"左侧列表模糊"},{key:"blurRight",name:"右侧列表模糊"},{key:"blurFooter",name:"底栏模糊"},{key:"blurExpanded",name:"展开播放背景模糊"}]
                        delegate: ColumnLayout {
                            required property var modelData
                            Layout.fillWidth: true; Layout.preferredWidth: 1; Layout.minimumWidth: 0
                            visible: settingsBridge.appearanceMode === 4 || modelData.key === "blurExpanded"
                            UiText { Layout.fillWidth: true; text: modelData.name; color: Theme.secondary; wrapMode: Text.Wrap }
                            RowLayout {
                                Layout.fillWidth: true; spacing: 6
                                Slider {
                                    objectName: "appearanceBlurSlider-" + modelData.key
                                    Layout.fillWidth: true; Layout.minimumWidth: 20
                                    from: 0; to: 50; stepSize: 0.1
                                    value: settingsBridge.appearanceDraft[modelData.key] || 0
                                    onMoved: settingsBridge.editAppearance(modelData.key, value)
                                }
                                SettingsNumber {
                                    objectName: "appearanceBlur-" + modelData.key
                                    controlPrefix: objectName
                                    suffix: ""
                                    Layout.preferredWidth: 106
                                    inputMethodHints: Qt.ImhFormattedNumbersOnly
                                    font.family: Theme.fontFamily; font.pixelSize: 14
                                    from: 0; to: 500; editable: true
                                    value: Math.round(Number(settingsBridge.appearanceDraft[modelData.key] || 0) * 10)
                                    validator: DoubleValidator { bottom: 0; top: 50; decimals: 1 }
                                    textFromValue: function(value, locale) { return Number(value / 10).toLocaleString(locale, 'f', 1) }
                                    valueFromText: function(text, locale) { return Math.round(Number.fromLocaleString(locale, text) * 10) }
                                    onValueModified: settingsBridge.editAppearance(modelData.key, value / 10)
                                }
                            }
                        }
                    }
                }
            }
            Rectangle { Layout.fillWidth: true; height: 1; color: Theme.border }
            UiText { text: "已保存的外观"; color: Theme.text; basePixelSize: 20; font.weight: Font.DemiBold }
            Repeater {
                model: settingsBridge.appearances
                delegate: Rectangle {
                    id: history
                    required property var modelData
                    Layout.fillWidth: true
                    implicitHeight: historyBody.implicitHeight + 28
                    color: Theme.card
                    radius: 10
                    border.color: history.modelData.active ? Theme.accent : Theme.border
                    GridLayout {
                        id: historyBody
                        anchors { left: parent.left; right: parent.right; top: parent.top; margins: 14 }
                        columns: 2; columnSpacing: 8; rowSpacing: 8
                        UiText {
                            Layout.row: 0; Layout.column: 0
                            Layout.fillWidth: true; Layout.minimumWidth: 0
                            text: history.modelData.name + (history.modelData.mode === "image" ? " · 图片" : " · 调色盘") + (history.modelData.active ? " · 正在使用" : "")
                            wrapMode: page.compactEditor ? Text.Wrap : Text.NoWrap
                            maximumLineCount: page.compactEditor ? 2 : 1
                            elide: Text.ElideRight
                            color: Theme.text
                            font.weight: Font.DemiBold
                        }
                        Flow {
                            Layout.row: 1; Layout.column: 0
                            Layout.fillWidth: true; Layout.minimumWidth: 0
                            spacing: page.compactEditor ? 5 : 8
                            HistoryAction { text: "使用"; onClicked: if (settingsBridge.useAppearance(history.modelData.id)) page.backRequested() }
                            HistoryAction { text: "重命名"; onClicked: { page.renameId = history.modelData.id; renameField.text = history.modelData.name; renameDialog.open() } }
                            HistoryAction { text: "删除"; onClicked: { page.removeId = history.modelData.id; removeDialog.open() } }
                        }
                        HistoryPreview {
                            objectName: "appearanceHistoryLight-" + history.modelData.id
                            Layout.row: 0; Layout.column: 1
                            Layout.rowSpan: single ? 2 : 1
                            single: !history.modelData.followSystem
                            label: single ? "" : "浅色"
                            imageMode: history.modelData.mode === "image"
                            colors: history.modelData.lightPreview
                        }
                        HistoryPreview {
                            objectName: "appearanceHistoryDark-" + history.modelData.id
                            Layout.row: 1; Layout.column: 1
                            visible: history.modelData.followSystem
                            label: "深色"
                            imageMode: history.modelData.mode === "image"
                            colors: history.modelData.darkPreview || ({})
                        }
                    }
                }
            }
            UiText { Layout.fillWidth: true; text: settingsBridge.status; textFormat: Text.PlainText; wrapMode: Text.Wrap; color: Theme.accent }
            Item { Layout.preferredHeight: 16 }
        }
    }
    } // editor layout
    FileDialog { id: imagePicker; title: "选择背景图片"; nameFilters: ["图片 (*.png *.jpg *.jpeg *.bmp *.webp)"]; onAccepted: settingsBridge.editAppearance(page.imageKey, selectedFile) }
    ConfirmDialog {
        id: unsaved
        objectName: "appearanceUnsavedDialog"
        parent: page.Overlay.overlay
        anchors.centerIn: parent
        width: Math.min(460, page.width - 20)
        modal: true
        title: "外观尚未保存"
        property string saveError: ""
        onOpened: saveError = ""
        onRejected: page.leaveRejected()
        contentItem: ColumnLayout {
            Label { text: "修改尚未保存，是否退出？"; wrapMode: Text.Wrap }
            Label { Layout.fillWidth: true; visible: unsaved.saveError.length > 0; text: unsaved.saveError; wrapMode: Text.Wrap; color: Theme.accent }
        }
        footer: DialogButtonBox {
            background: null
            objectName: "appearanceUnsavedActions"
            alignment: Qt.AlignRight; spacing: 8; leftPadding: 18; rightPadding: 18; topPadding: 10; bottomPadding: 16
            ShellButton { objectName: "appearanceLeaveCancel"; text: "取消"; DialogButtonBox.buttonRole: DialogButtonBox.ActionRole; onClicked: unsaved.reject() }
            ShellButton { objectName: "appearanceLeaveDiscard"; text: "放弃修改"; DialogButtonBox.buttonRole: DialogButtonBox.ActionRole; onClicked: { settingsBridge.discardAppearance(); unsaved.close(); page.backRequested() } }
            ShellButton { objectName: "appearanceLeaveSave"; text: "保存"; primary: true; DialogButtonBox.buttonRole: DialogButtonBox.ActionRole; onClicked: { if (settingsBridge.saveAppearance(false)) { unsaved.close(); page.backRequested() } else unsaved.saveError = settingsBridge.status } }
        }
    }
    ConfirmDialog {
        id: renameDialog
        parent: page.Overlay.overlay
        anchors.centerIn: parent
        width: Math.min(420, page.width - 20)
        modal: true
        title: "重命名外观"
        contentItem: EntryField { id: renameField; selectByMouse: true }
        footer: RowLayout {
            spacing: 8
            ShellButton { text: "取消"; onClicked: renameDialog.close() }
            ShellButton { text: "保存"; primary: true; onClicked: if (settingsBridge.renameAppearance(page.renameId, renameField.text)) renameDialog.close() }
        }
    }
    ConfirmDialog {
        id: removeDialog
        parent: page.Overlay.overlay
        anchors.centerIn: parent
        width: Math.min(420, page.width - 20)
        modal: true
        title: "删除保存的外观？"
        standardButtons: Dialog.Ok | Dialog.Cancel
        contentItem: Label { text: "只删除外观记录，保留原始图片文件。"; wrapMode: Text.Wrap }
        onAccepted: settingsBridge.removeAppearance(page.removeId)
    }
}
