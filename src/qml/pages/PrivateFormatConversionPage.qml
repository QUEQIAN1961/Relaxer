import QtQuick
import QtQuick.Controls
import QtQuick.Dialogs
import QtQuick.Layouts
import "../components"
import "../theme"

AudioSettingsPage {
    id: page
    objectName: "privateFormatConversionPage"
    title: "私有格式转换"
    form: ColumnLayout {
        id: body
        objectName: "privateAudioConversionForm"
        property var localFiles: []
        property url outputFolder
        property bool wasConverting: false
        readonly property bool dialogVisible: sourcePicker.visible || outputPicker.visible
        readonly property var resultsByFile: {
            const byFile = new Map()
            for (const item of onlineDownloads.conversionResults)
                if (item.fileUrl) byFile.set(fileKeyForUrl(item.fileUrl), item)
            return byFile
        }
        readonly property var queue: {
            const rows = new Map()
            for (const item of onlineDownloads.pendingConversions)
                rows.set(fileKeyForUrl(item.fileUrl), {data: item, download: true})
            for (const item of localFiles) {
                const key = fileKeyForUrl(item.fileUrl)
                if (!rows.has(key)) rows.set(key, {data: item, download: false})
            }
            return Array.from(rows.values(), row => {
                const result = resultsByFile.get(fileKeyForUrl(row.data.fileUrl))
                return {name: row.data.name, format: result?.format || row.data.format,
                        fileUrl: row.data.fileUrl, download: row.download,
                        state: result?.state === "completed" ? "waiting" : result?.state || "waiting",
                        error: result?.state === "failed" ? result.error : ""}
            })
        }

        spacing: 14

        function fileKeyForUrl(url) {
            const path = String(url)
            return Qt.platform.os === "windows" ? path.toLowerCase() : path
        }

        function addFiles(urls) {
            const selected = localFiles.slice()
            const seen = new Set(queue.map(item => fileKeyForUrl(item.fileUrl)))
            for (const url of urls) {
                const item = onlineDownloads.conversionFileInfo(url)
                if (!item.fileUrl) continue
                const key = fileKeyForUrl(item.fileUrl)
                if (seen.has(key)) continue
                selected.push(item)
                seen.add(key)
            }
            localFiles = selected
        }

        function removeFile(url) {
            const key = fileKeyForUrl(url)
            localFiles = localFiles.filter(item => fileKeyForUrl(item.fileUrl) !== key)
        }

        function convert(urls) {
            onlineDownloads.convertFiles(urls, outputFolder, fileKey.text, addToLibrary.checked)
            fileKey.clear()
        }

        function statusText(state) {
            switch (state) {
            case "queued": return "排队中"
            case "converting": return "转换中"
            case "completed": return "已导出"
            case "failed": return "转换失败"
            default: return "待转换"
            }
        }

        Component.onCompleted: wasConverting = onlineDownloads.conversionBusy

        Connections {
            target: onlineDownloads
            function onConversionsChanged() {
                if (onlineDownloads.conversionBusy) {
                    body.wasConverting = true
                } else if (body.wasConverting) {
                    body.wasConverting = false
                    body.localFiles = body.localFiles.filter(
                        item => body.resultsByFile.get(body.fileKeyForUrl(item.fileUrl))?.state !== "completed")
                }
            }
        }

        SettingsCard {
            title: "转换队列"
            Flow {
                Layout.fillWidth: true
                spacing: 8
                ShellButton {
                    objectName: "choosePrivateAudioFiles"
                    text: "添加文件…"
                    enabled: !onlineDownloads.conversionBusy
                    onClicked: sourcePicker.open()
                }
                ShellButton {
                    objectName: "startPrivateAudioConversion"
                    text: onlineDownloads.conversionBusy ? "正在转换…" : "开始转换"
                    primary: true
                    enabled: body.queue.length > 0 && !onlineDownloads.conversionBusy
                    onClicked: body.convert(body.queue.map(item => item.fileUrl))
                }
            }
            UiText {
                Layout.fillWidth: true
                visible: body.queue.length === 0
                text: "添加本地私有音频。待转换的下载会自动出现在这里。"
                color: Theme.secondary
                wrapMode: Text.Wrap
            }
            ListView {
                objectName: "privateAudioQueueList"
                Layout.fillWidth: true
                Layout.preferredHeight: Math.max(48, Math.min(contentHeight, 300))
                visible: count > 0
                boundsBehavior: Flickable.StopAtBounds
                clip: true
                model: body.queue
                delegate: fileRow
                ScrollBar.vertical: ScrollBar {}
            }
        }

        SettingsCard {
            title: "导出设置"
            SettingsGroup {
                SettingsRow {
                    label: "导出位置"
                    ShellButton {
                        objectName: "chooseConvertedAudioFolder"
                        text: "选择目录…"
                        enabled: !onlineDownloads.conversionBusy
                        onClicked: outputPicker.open()
                    }
                }
                UiText {
                    Layout.fillWidth: true
                    text: String(body.outputFolder).length
                          ? decodeURIComponent(String(body.outputFolder)).replace(/^file:\/\/\//, "")
                          : onlineDownloads.downloadDirectory
                    elide: Text.ElideMiddle
                    color: Theme.secondary
                    textFormat: Text.PlainText
                }
                SettingsRow {
                    label: "文件密钥（如需要）"
                    EntryField {
                        id: fileKey
                        objectName: "privateAudioKey"
                        width: Math.min(parent.width, 230)
                        placeholderText: "输入文件对应的密钥"
                        echoMode: TextInput.Password
                    }
                }
                SettingsRow {
                    label: "转换后入库"
                    ToggleButton { id: addToLibrary; text: checked ? "已开启" : "已关闭"; checked: true }
                }
            }
        }

        SettingsCard {
            title: "转换结果"
            visible: onlineDownloads.conversionResults.length > 0
            ListView {
                objectName: "privateAudioResultList"
                Layout.fillWidth: true
                Layout.preferredHeight: Math.max(48, Math.min(contentHeight, 300))
                boundsBehavior: Flickable.StopAtBounds
                clip: true
                model: onlineDownloads.conversionResults
                delegate: fileRow
                ScrollBar.vertical: ScrollBar {}
            }
        }

        SettingsCard {
            objectName: "privateAudioFormatList"
            title: "常见私有格式"
            Repeater {
                model: [
                    {platform: "网易云音乐", extensions: ".ncm", detail: "可还原为 MP3 或 FLAC。"},
                    {platform: "QQ 音乐", extensions: ".qmc0 / .qmcflac / .mflac / .mgg / .tkm", detail: "保留原音频编码。文件没有内置密钥时，需填写对应的 EKey。"},
                    {platform: "酷狗音乐", extensions: ".kgm / .kgma / .vpr", detail: "支持 v3、v4。新版 .kgg（v5）暂不支持。"},
                    {platform: "汽水音乐", extensions: ".qishui / 加密 .m4a、.mp4", detail: "支持 CENC 音频，需匹配的文件密钥。按原编码导出，如 M4A、FLAC。"}
                ]
                delegate: ColumnLayout {
                    required property var modelData
                    Layout.fillWidth: true
                    spacing: 5
                    UiText {
                        Layout.fillWidth: true
                        text: modelData.platform
                        font.weight: Font.DemiBold
                    }
                    UiText {
                        Layout.fillWidth: true
                        text: modelData.extensions
                        textFormat: Text.PlainText
                        wrapMode: Text.WrapAnywhere
                    }
                    UiText {
                        Layout.fillWidth: true
                        text: modelData.detail
                        color: Theme.secondary
                        wrapMode: Text.Wrap
                    }
                }
            }
        }

        Component {
            id: fileRow
            Item {
                id: row
                required property var modelData
                readonly property bool resultRow: ListView.view.objectName === "privateAudioResultList"
                readonly property bool compact: width < 520
                readonly property string fileState: modelData.state || "failed"
                readonly property string detail: modelData.error
                    || (modelData.outputName ? "导出文件 · " + modelData.outputName : "")
                width: ListView.view.width
                height: rowContent.implicitHeight + 16

                GridLayout {
                    id: rowContent
                    x: 4
                    y: 8
                    width: Math.max(0, parent.width - 16)
                    columns: row.compact ? 3 : 4
                    rowSpacing: 5
                    columnSpacing: 12
                    UiText {
                        Layout.columnSpan: row.compact ? 3 : 1
                        Layout.minimumWidth: 0
                        Layout.fillWidth: true
                        text: row.modelData.name
                        font.weight: Font.DemiBold
                        elide: Text.ElideMiddle
                        textFormat: Text.PlainText
                        HoverHandler { id: nameHover }
                        HintBubble { visible: nameHover.hovered && parent.truncated; text: row.modelData.name }
                    }
                    UiText {
                        Layout.minimumWidth: 0
                        Layout.preferredWidth: row.compact ? -1 : 76
                        text: row.modelData.format === "QISHUI" ? "CENC" : row.modelData.format || "—"
                        elide: Text.ElideRight
                        color: Theme.secondary
                        textFormat: Text.PlainText
                    }
                    UiText {
                        Layout.preferredWidth: row.compact ? -1 : 74
                        Layout.fillWidth: row.compact
                        text: body.statusText(row.fileState)
                        color: row.fileState === "failed" || row.fileState === "converting" ? Theme.accent : Theme.secondary
                    }
                    ShellButton {
                        visible: !row.resultRow
                        enabled: !onlineDownloads.conversionBusy
                        text: row.modelData.download ? "转换" : "移除"
                        onClicked: {
                            if (row.modelData.download)
                                body.convert([row.modelData.fileUrl])
                            else
                                body.removeFile(row.modelData.fileUrl)
                        }
                    }
                    UiText {
                        visible: row.detail.length > 0
                        Layout.columnSpan: rowContent.columns
                        Layout.fillWidth: true
                        text: row.detail
                        textFormat: Text.PlainText
                        color: Theme.secondary
                        wrapMode: Text.WrapAnywhere
                    }
                }
                Rectangle {
                    anchors.left: parent.left
                    anchors.right: parent.right
                    anchors.bottom: parent.bottom
                    height: 1
                    color: Theme.border
                }
            }
        }

        FileDialog {
            id: sourcePicker
            title: "添加私有格式文件"
            fileMode: FileDialog.OpenFiles
            nameFilters: ["私有音频 (*.ncm *.qmc* *.mflac* *.mgg* *.tkm *.bkc* *.mmp4 *.kgm* *.vpr* *.kgg *.qishui *.m4a *.mp4)", "所有文件 (*)"]
            onAccepted: body.addFiles(selectedFiles)
        }
        FolderDialog {
            id: outputPicker
            title: "选择导出目录"
            onAccepted: body.outputFolder = selectedFolder
        }
    }
}

