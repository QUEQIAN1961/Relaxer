import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Dialogs
import QtQuick.Window
import "../components"
import "../theme"
import "." as Pages

ColumnLayout {
    id: page
    component CloudMarkerRow: SettingsRow {
        id: markerRow
        required property string preference
        readonly property int selectedMode: settingsBridge.values[preference]
        objectName: preference
        optionLabels: ["无", "云朵", "平台 Logo"]
        ChoiceBox {
            objectName: markerRow.preference + "Dropdown"
            visible: !markerRow.optionsInline
            width: Math.min(260, parent.width)
            model: markerRow.optionLabels
            currentIndex: markerRow.selectedMode
            Accessible.name: markerRow.label
            onActivated: index => settingsBridge.setPreference(markerRow.preference, index)
        }
        Repeater {
            model: markerRow.optionLabels
            ShellButton {
                required property int index
                required property string modelData
                objectName: markerRow.preference + "Option-" + index
                visible: markerRow.optionsInline
                text: modelData
                primary: markerRow.selectedMode === index
                Accessible.role: Accessible.RadioButton
                Accessible.checkable: true
                Accessible.checked: primary
                onClicked: settingsBridge.setPreference(markerRow.preference, index)
            }
        }
    }
    objectName: "settingsPage"
    readonly property var vst3: typeof vst3Preview !== "undefined" ? vst3Preview : null
    function canUnloadPage(){return !lyricColorEditor.visible&&!fontDialog.visible&&!discoveryActions.visible&&!sidebarEditor.visible&&!storageFolderPicker.visible}
    component DirectoryRow: Item {
        id: directoryRow
        property string label
        property string description
        property string folderPath
        property string pathObjectName
        default property alias actions: actionRow.data
        readonly property bool stacked: parent && parent.stacked !== undefined ? parent.stacked : width < 620
        readonly property real headingHeight: Math.max(titleText.implicitHeight, actionRow.height)
        readonly property real labelWidth: Math.min(width * .45,
            Math.max(Math.min(220, width * .32) * .7, Math.ceil(titleText.implicitWidth) + 2))
        Layout.fillWidth: true
        Layout.minimumWidth: 0
        implicitHeight: descriptionText.visible ? descriptionText.y + descriptionText.height
                                                : Math.max(headingHeight, pathText.y + pathText.height)
        UiText {
            id: titleText
            objectName: directoryRow.objectName + "LabelText"
            width: directoryRow.stacked ? Math.max(0, actionRow.x - 8) : directoryRow.labelWidth
            height: directoryRow.headingHeight
            text: directoryRow.label
            textFormat: Text.PlainText
            elide: Text.ElideRight
            verticalAlignment: Text.AlignVCenter
            basePixelSize: 14
        }
        Row {
            id: actionRow
            anchors.right: parent.right
            height: Theme.controlHeight
            spacing: 8
        }
        UiText {
            id: pathText
            objectName: directoryRow.pathObjectName
            x: directoryRow.stacked ? 0 : titleText.width + 24 * .7
            y: directoryRow.stacked ? directoryRow.headingHeight + 4 : 0
            width: directoryRow.stacked ? directoryRow.width : Math.max(0, actionRow.x - 8 - x)
            height: Theme.controlHeight
            text: directoryRow.folderPath
            textFormat: Text.PlainText
            elide: Text.ElideMiddle
            verticalAlignment: Text.AlignVCenter
            color: Theme.secondary
            basePixelSize: 13
            HoverHandler { id: pathHover }
            HintBubble { visible: pathHover.hovered; text: directoryRow.folderPath }
        }
        UiText {
            id: descriptionText
            x: pathText.x
            y: pathText.y + pathText.height + 3
            width: directoryRow.width - x
            visible: text.length > 0
            text: directoryRow.description
            wrapMode: Text.Wrap
            color: Theme.secondary
            basePixelSize: 12
        }
    }
    function chooseStorageFolder(music){
        storageFolderPicker.music=music
        storageFolderPicker.currentFolder=onlineDownloads.directoryUrl(music)
        storageFolderPicker.open()
    }
    function savePageState(){return {y:scroll.contentItem?scroll.contentItem.contentY:0}}
    function restorePageState(state){Qt.callLater(function(){if(scroll.contentItem)scroll.contentItem.contentY=Math.max(0,Math.min(Number(state.y||0),scroll.contentItem.contentHeight-scroll.contentItem.height))})}
    property var widthScrollAnchor:null
    property Item widthAnchorItem:null
    property bool widthTransitionChanging:false
    property string widthAnchorSignature:""
    property int widthAnchorStableFrames:0
    function widthAnchorKey(item){
        const name=item.objectName||""
        if(item instanceof SettingsRow||item instanceof DirectoryRow)return name||"row:"+item.label
        if(item instanceof SettingsGroup)return name||"group:"+item.title
        if(item instanceof SettingsCard)return name||"card:"+item.title
        return name==="settingsPlatformsCard"||name==="settingsAiCard"||name==="settingsAboutCard"||
            name==="shortcutsPage"||name.indexOf("shortcutRow-")===0?name:""
    }
    function findWidthAnchor(item,key){
        if(!item.visible||item.width<=0||item.height<=0)return null
        if(widthAnchorKey(item)===key)return item
        for(const child of item.children){const match=findWidthAnchor(child,key);if(match)return match}
        return null
    }
    function beginWidthTransition(){
        const view=scroll.contentItem
        if(!view)return
        settingsWheel.stop();view.cancelFlick()
        const top=view.contentY,origin=view.originY
        let anchor=null,anchorY=-Infinity
        // Follow a logical setting, not a pixel offset or a fraction of the
        // entire page: rows above it gain height when their controls wrap.
        function visit(item){
            if(!item.visible||item.width<=0||item.height<=0)return
            if(page.widthAnchorKey(item)){
                const y=item.mapToItem(view.contentItem,0,0).y
                if(y<=top+.5&&y>=anchorY){anchor=item;anchorY=y}
            }
            for(const child of item.children)visit(child)
        }
        visit(settingsContent)
        const offset=anchor?top-anchorY:0
        widthAnchorItem=anchor
        widthScrollAnchor={key:anchor?widthAnchorKey(anchor):"",y:top,offset:offset,
            fraction:anchor&&offset>=0&&offset<anchor.height?offset/anchor.height:-1,
            edge:top<=origin+.5?"top":view.atYEnd?"bottom":""}
        widthAnchorSignature="";widthAnchorStableFrames=0;widthTransitionChanging=true
    }
    function endWidthTransition(){widthTransitionChanging=false}
    function restoreWidthScrollAnchor(){
        const anchor=widthScrollAnchor,view=scroll.contentItem
        if(!anchor||!view)return ""
        // Settings notifications may recreate delegates during a width change.
        if(!widthAnchorItem&&anchor.key)widthAnchorItem=findWidthAnchor(settingsContent,anchor.key)
        const origin=view.originY,bottom=origin+Math.max(0,view.contentHeight-view.height)
        let y=anchor.y,itemY=0,itemHeight=0
        if(widthAnchorItem&&widthAnchorItem.visible){
            itemY=widthAnchorItem.mapToItem(view.contentItem,0,0).y;itemHeight=widthAnchorItem.height
            y=itemY+(anchor.fraction>=0?anchor.fraction*itemHeight:anchor.offset)
        }
        if(anchor.edge==="top")y=origin
        else if(anchor.edge==="bottom")y=bottom
        view.contentY=Math.max(origin,Math.min(y,bottom))
        return [itemY,itemHeight,view.contentHeight,view.height,scroll.availableWidth].join(":")
    }
    onVisibleChanged:if(!visible){widthScrollAnchor=null;widthAnchorItem=null;widthTransitionChanging=false}
    FrameAnimation {
        running:page.widthScrollAnchor!==null&&page.visible
        onTriggered:{
            const signature=page.restoreWidthScrollAnchor()
            if(!page.widthTransitionChanging&&signature===page.widthAnchorSignature)page.widthAnchorStableFrames++
            else page.widthAnchorStableFrames=0
            page.widthAnchorSignature=signature
            // Keep anchoring through the final layout polish, including the
            // zero-duration transition used when animations are disabled.
            if(page.widthAnchorStableFrames>=2){page.widthScrollAnchor=null;page.widthAnchorItem=null}
        }
    }
    Binding {target:scroll.contentItem;property:"interactive";value:false;when:page.widthScrollAnchor!==null;restoreMode:Binding.RestoreBindingOrValue}
    signal aiRequested()
    signal platformsRequested()
    signal appearanceRequested()
    signal shortcutsRequested()
    signal versionLogRequested()
    signal equalizerRequested()
    signal vst3Requested()
    signal midiRequested()
    signal midiImportRequested()
    signal privateFormatConversionRequested()
    Layout.fillWidth: true
    Layout.fillHeight: true
    Layout.minimumWidth: 0
    Layout.minimumHeight: 0
    spacing: 0

    UiText { objectName:"settingsHeading";Layout.bottomMargin:16;text: "设置"; color: Theme.text; basePixelSize: 30; font.weight: Font.DemiBold }
    Rectangle { objectName:"settingsHeadingDivider";Layout.fillWidth: true; height: 1; color: Theme.border }
    ScrollView {
        id: scroll
        objectName: "settingsScroll"
        Layout.fillWidth: true
        Layout.fillHeight: true
        contentWidth: availableWidth
        contentHeight: settingsContent.implicitHeight + 32
        clip: true
        function stopAtEdges() { if (contentItem && contentItem.boundsBehavior !== undefined) { contentItem.boundsBehavior = Flickable.StopAtBounds; contentItem.boundsMovement = Flickable.StopAtBounds } }
        Component.onCompleted: Qt.callLater(stopAtEdges)
        onContentItemChanged: Qt.callLater(stopAtEdges)
        SmoothWheelHandler { id:settingsWheel;flickable: scroll.contentItem as Flickable }
        ColumnLayout {
            id: settingsContent;y:16
            width: scroll.availableWidth
            height: implicitHeight
            spacing: 18
            SettingsCard {title:"外观";objectName:"settingsAppearanceCard"
                    SettingsGroup {
                        title:"主题与颜色";objectName:"settingsAppearanceGroup"
                        SettingsRow {
                            id:themeRow
                            objectName:"settingsAppearanceCell";label:"主题与配色";optionLabels:["浅色","深色","跟随系统","自定义"]
                            function chooseTheme(index){if(index===3){settingsBridge.beginAppearance();page.appearanceRequested()}else settingsBridge.setTheme(index)}
                            ChoiceBox {
                                visible:!themeRow.optionsInline
                                objectName:"qmlThemeSetting";width:Math.min(260,Math.max(120,parent.width-76))
                                model:["浅色","深色","跟随系统","自定义"];currentIndex:settingsBridge.values.theme
                                onActivated:themeRow.chooseTheme(currentIndex)
                            }
                            Repeater {
                                model:["浅色","深色","跟随系统","自定义"]
                                ShellButton {
                                    required property int index;required property string modelData
                                    objectName:"themeOption-"+index;visible:themeRow.optionsInline;text:modelData
                                    primary:settingsBridge.values.theme===index
                                    Accessible.role:Accessible.RadioButton;Accessible.checked:primary
                                    onClicked:themeRow.chooseTheme(index)
                                }
                            }
                            ShellButton {objectName:"editAppearance";visible:!themeRow.optionsInline;text:"编辑";onClicked:{settingsBridge.beginAppearance();page.appearanceRequested()}}
                        }
                        SettingsRow {id:lyricColorRow;label:"歌词颜色";optionLabels:["跟随文字颜色","自定义"]
                            ShellButton {objectName:"lyricColorSetting";visible:!lyricColorRow.optionsInline;text:"编辑颜色";onClicked:lyricColorEditor.open()}
                            ShellButton {objectName:"lyricColorFollowSetting";visible:lyricColorRow.optionsInline;text:"跟随文字颜色";primary:!settingsBridge.values.lyricColor;onClicked:settingsBridge.setPreference("lyricColor","")}
                            ShellButton {objectName:"lyricColorCustomSetting";visible:lyricColorRow.optionsInline;text:"自定义";primary:!!settingsBridge.values.lyricColor;onClicked:settingsBridge.chooseLyricColor(page.Window.window)}
                        }
                        SettingsRow {label:"展开播放背景";ToggleButton {objectName:"playerCoverBackground";text:"使用歌曲封面";checked:settingsBridge.values.playerCoverBackground;onClicked:settingsBridge.setPreference("playerCoverBackground",checked)}}
                    }
                    SettingsGroup {
                        title:"字体";objectName:"settingsFontGroup"
                        SettingsRow {label:"字体与应用区域";ShellButton {objectName:"uiFontSetting";text:"字体设置";onClicked:fontDialog.openSettings()}}
                        SettingsRow {label:"文字粗细";ToggleButton {objectName:"mutedBoldSetting";text:"右侧小字加粗";checked:settingsBridge.values.mutedBold;onClicked:settingsBridge.setPreference("mutedBold",checked)}}
                    }
                    SettingsGroup {
                        title:"界面与交互";objectName:"settingsInteractionGroup"
                        Repeater {model:[{key:"settingsEntryMode",label:"设置入口"},{key:"historyEntryMode",label:"历史记录入口"}]
                            SettingsRow {id:entryPositionRow;required property var modelData;label:modelData.label
                                Repeater {model:["列表","按钮"]
                                    ShellButton {required property int index;required property string modelData;objectName:entryPositionRow.modelData.key+"-"+index;text:modelData;primary:settingsBridge.values[entryPositionRow.modelData.key]===index;onClicked:settingsBridge.setPreference(entryPositionRow.modelData.key,index)}
                                }
                            }
                        }
                        SettingsRow {label:"音乐资料库侧栏";ShellButton {objectName:"customizeSidebar";text:"自定义侧栏";onClicked:sidebarEditor.openEditor()}}
                        SettingsRow {label:"歌曲封面";ToggleButton {objectName:"playlistCoversSetting";text:"显示封面";checked:settingsBridge.values.playlistCovers;onClicked:settingsBridge.setPreference("playlistCovers",checked)}}
                        SettingsRow {
                            label:"展示红心"
                            GridLayout {
                                id:favoriteDisplay
                                objectName:"favoriteDisplayScopeControl"
                                width:Math.min(parent.width,tiledWidth)
                                height:implicitHeight
                                columns:tiled?labels.length:1
                                columnSpacing:gap
                                rowSpacing:gap
                                readonly property var labels:["资料库","我的歌单","发现页"]
                                readonly property int scopes:settingsBridge.values.favoriteDisplayScopes
                                readonly property int gap:4
                                readonly property int buttonPadding:8
                                readonly property int markSize:18
                                readonly property int markGap:6
                                function optionWidth(text){
                                    // Track font changes as well as available width.
                                    const font=favoriteMetrics.font
                                    return Math.ceil(favoriteMetrics.advanceWidth(text))+markSize+markGap+2*buttonPadding
                                }
                                readonly property real tiledWidth:labels.reduce((sum,label)=>sum+optionWidth(label),gap*(labels.length-1))
                                readonly property bool tiled:Math.ceil(tiledWidth)<=Math.floor(width)
                                FontMetrics {
                                    id:favoriteMetrics
                                    font.family:Theme.fontFamily
                                    font.pixelSize:Theme.fontSize
                                    font.weight:Font.DemiBold
                                }
                                Repeater {
                                    model:favoriteDisplay.labels
                                    delegate:ToggleButton {
                                        required property int index
                                        required property string modelData
                                        readonly property int scope:1<<index
                                        objectName:"favoriteDisplayScope-"+index
                                        Layout.fillWidth:true
                                        Layout.minimumWidth:0
                                        Layout.preferredWidth:favoriteDisplay.optionWidth(modelData)
                                        leftPadding:favoriteDisplay.buttonPadding
                                        rightPadding:favoriteDisplay.buttonPadding
                                        indicatorSize:favoriteDisplay.markSize
                                        indicatorSpacing:favoriteDisplay.markGap
                                        font:favoriteMetrics.font
                                        text:modelData
                                        checked:(favoriteDisplay.scopes&scope)!==0
                                        onClicked:{
                                            if(!settingsBridge.setPreference("favoriteDisplayScopes",favoriteDisplay.scopes^scope))
                                                checked=Qt.binding(()=>(favoriteDisplay.scopes&scope)!==0)
                                        }
                                    }
                                }
                            }
                        }
                        SettingsRow {id:closeRow;objectName:"settingsCloseCell";label:"关闭窗口时";optionLabels:["退出播放器","最小化到系统托盘"]
                            ChoiceBox {objectName:"closeSetting";visible:!closeRow.optionsInline;width:Math.min(280,parent.width);model:["退出播放器","最小化到系统托盘"];currentIndex:settingsBridge.values.closeToTray?1:0;onActivated:settingsBridge.setPreference("closeToTray",currentIndex===1)}
                            Repeater {
                                model:["退出播放器","最小化到系统托盘"]
                                ShellButton {
                                    required property int index;required property string modelData
                                    objectName:"closeOption-"+index;visible:closeRow.optionsInline;text:modelData
                                    primary:settingsBridge.values.closeToTray===(index===1)
                                    Accessible.role:Accessible.RadioButton;Accessible.checked:primary
                                    onClicked:settingsBridge.setPreference("closeToTray",index===1)
                                }
                            }
                        }
                    }
                    SettingsGroup {title:"动画";objectName:"settingsAnimationGroup"
                        SettingsRow {objectName:"uiGpuAccelerationRow";label:"启动GPU加速"
                            RowLayout {
                                width:parent.width;spacing:8
                                ToggleButton {objectName:"uiGpuAccelerationSetting";text:"启用";checked:settingsBridge.values.uiGpuAcceleration;onClicked:settingsBridge.setPreference("uiGpuAcceleration",checked)
                                    HintBubble {visible:parent.hovered;text:"更改后下次启动生效；关闭后使用软件绘图，玻璃效果会简化。"}
                                }
                                UiText {objectName:"uiGpuAccelerationHint";Layout.fillWidth:true;Layout.alignment:Qt.AlignVCenter;text:settingsBridge.gpuAccelerationRestartRequired?"已保存，重启生效":"重启后生效";basePixelSize:12;color:Theme.secondary;maximumLineCount:1;elide:Text.ElideRight}
                            }
                        }
                        SettingsRow {id:animationRow;label:"动画效果";optionLabels:["全量动画","少量动画","关闭动画"]
                            ChoiceBox {objectName:"animationModeSetting";visible:!animationRow.optionsInline;width:Math.min(280,parent.width);model:["全量动画","少量动画","关闭动画"];currentIndex:settingsBridge.values.animationMode;onActivated:settingsBridge.setPreference("animationMode",currentIndex)}
                            Repeater {model:["全量动画","少量动画","关闭动画"]
                                ShellButton {required property int index;required property string modelData;objectName:"animationOption-"+index;visible:animationRow.optionsInline;text:modelData;primary:settingsBridge.values.animationMode===index;onClicked:settingsBridge.setPreference("animationMode",index)}
                            }
                        }
                        SettingsRow {
                            objectName: "headerCollapseSetting"
                            label: "页头独立收起"
                            ToggleButton {
                                objectName: "playlistHeaderAnimationSetting"; text: "歌单"
                                checked: settingsBridge.values.playlistHeaderAnimation
                                onClicked: settingsBridge.setPreference("playlistHeaderAnimation", checked)
                            }
                            ToggleButton {
                                objectName: "profileHeaderAnimationSetting"; text: "个人"
                                checked: settingsBridge.values.profileHeaderAnimation
                                onClicked: settingsBridge.setPreference("profileHeaderAnimation", checked)
                            }
                            ToolButton {
                                id: headerHelp
                                objectName: "headerCollapseHelp"
                                width: 28; height: Theme.controlHeight; padding: 0
                                text: "?"; font.pixelSize: 14
                                hoverEnabled: true; focusPolicy: Qt.TabFocus
                                Accessible.name: "页头收起说明"
                                onClicked: helpPopup.visible ? helpPopup.close() : helpPopup.open()
                                onVisibleChanged: if (!visible && helpPopup) helpPopup.close()
                                background: Item {
                                    Rectangle {
                                        anchors.centerIn: parent
                                        width: 24; height: width; radius: width / 2
                                        color: headerHelp.down ? Theme.pressed : headerHelp.hovered || helpPopup.visible ? Theme.hover : Theme.card
                                        border.color: headerHelp.activeFocus ? Theme.accent : Theme.border
                                    }
                                }
                                Popup {
                                    id: helpPopup
                                    objectName: "headerCollapseHelpPopup"
                                    parent: headerHelp
                                    popupType: Popup.Item
                                    x: parent.width - width; y: parent.height + 4
                                    width: 256; margins: 8; padding: 12
                                    focus: true
                                    closePolicy: Popup.CloseOnEscape | Popup.CloseOnPressOutsideParent
                                    onOpened: contentItem.forceActiveFocus()
                                    contentItem: UiText {
                                        text: "勾选后，滚动时页头会单独收起。取消勾选后，页头随列表一起滚动。"
                                        wrapMode: Text.Wrap
                                        color: Theme.text; basePixelSize: 13
                                        Keys.onShortcutOverride: event => {
                                            if (event.key === Qt.Key_Escape) event.accepted = true
                                        }
                                        Keys.onEscapePressed: helpPopup.close()
                                    }
                                    background: Rectangle { radius: 8; color: Theme.card; border.color: Theme.border }
                                }
                            }
                        }
                    }
            }
            SettingsCard {title:"发现";objectName:"settingsDiscoveryCard"
                SettingsGroup {title:"发现页";objectName:"settingsDiscoveryGroup"
                    SettingsRow {label:"发现页歌曲快捷功能";ShellButton {objectName:"customizeDiscoveryActions";text:"自定义快捷功能";onClicked:discoveryActions.openEditor()}}
                    SettingsRow {
                        objectName: "vipMarkModeSetting"
                        label: "会员标识"
                        ToggleButton {
                            objectName: "vipMarkAccount"
                            text: "账号"
                            checked: settingsBridge.values.showAccountVip
                            onClicked: settingsBridge.setPreference("vipMarkMode", checked
                                ? (settingsBridge.values.showSongVip ? 2 : 1)
                                : (settingsBridge.values.showSongVip ? 0 : 3))
                        }
                        ToggleButton {
                            objectName: "vipMarkSong"
                            text: "歌曲"
                            checked: settingsBridge.values.showSongVip
                            onClicked: settingsBridge.setPreference("vipMarkMode", checked
                                ? (settingsBridge.values.showAccountVip ? 2 : 0)
                                : (settingsBridge.values.showAccountVip ? 1 : 3))
                        }
                    }
                }
                SettingsGroup {
                    title: "云端资源"
                    objectName: "settingsCloudResourcesGroup"
                    CloudMarkerRow { preference: "cloudSongMarkMode"; label: "云端歌曲标记" }
                    CloudMarkerRow { preference: "cloudPlaylistMarkMode"; label: "云端歌单标记" }
                    SettingsRow {
                        objectName: "cloudSongMarkScopes"
                        label: "歌曲标记显示"
                        Repeater {
                            model: ["个人", "固定歌单", "自建歌单"]
                            ToggleButton {
                                required property int index
                                required property string modelData
                                readonly property int scope: 1 << index
                                objectName: "cloudSongMarkScope-" + index
                                text: modelData
                                checked: (settingsBridge.values.cloudSongMarkScopes & scope) !== 0
                                onClicked: {
                                    const previous = settingsBridge.values.cloudSongMarkScopes
                                    if (!settingsBridge.setPreference("cloudSongMarkScopes", checked ? previous | scope : previous & ~scope))
                                        checked = Qt.binding(() => (settingsBridge.values.cloudSongMarkScopes & scope) !== 0)
                                }
                            }
                        }
                    }
                }
            }
            SettingsCard {title:"播放";objectName:"settingsPlaybackCard"
                    SettingsGroup {
                        title:"播放行为";objectName:"settingsPlaybackGroup"
                        SettingsRow {objectName:"settingsThresholdCell";label:"有效播放比例"
                            SettingsNumber {objectName:"qmlThresholdSetting";from:70;to:100;value:settingsBridge.values.threshold;onValueModified:settingsBridge.setPreference("threshold",value)}
                        }
                        SettingsRow {label:"播放淡入淡出";ToggleButton {objectName:"playbackFadeSetting";text:"启用";checked:settingsBridge.values.playbackFade;onClicked:settingsBridge.setPreference("playbackFade",checked)}}
                        SettingsRow {id:onlineVideoRow;label:"在线视频播放";optionLabels:["视频","只音频"]
                            ChoiceBox {objectName:"onlineVideoModeSetting";visible:!onlineVideoRow.optionsInline;width:Math.min(260,parent.width);model:["视频","只音频"];currentIndex:settingsBridge.values.onlineVideoMode;onActivated:settingsBridge.setPreference("onlineVideoMode",currentIndex)}
                            Repeater {model:["视频","只音频"]
                                ShellButton {required property int index;required property string modelData;objectName:"onlineVideoMode-"+index;visible:onlineVideoRow.optionsInline;text:modelData;primary:settingsBridge.values.onlineVideoMode===index;onClicked:settingsBridge.setPreference("onlineVideoMode",index)}
                            }
                        }
                        SettingsRow {id:localVideoRow;label:"本地视频播放";optionLabels:["视频","只音频"]
                            ChoiceBox {objectName:"localVideoModeSetting";visible:!localVideoRow.optionsInline;width:Math.min(260,parent.width);model:["视频","只音频"];currentIndex:settingsBridge.values.localVideoMode;onActivated:settingsBridge.setPreference("localVideoMode",currentIndex)}
                            Repeater {model:["视频","只音频"]
                                ShellButton {required property int index;required property string modelData;objectName:"localVideoMode-"+index;visible:localVideoRow.optionsInline;text:modelData;primary:settingsBridge.values.localVideoMode===index;onClicked:settingsBridge.setPreference("localVideoMode",index)}
                            }
                        }
                        SettingsRow {label:"本地视频歌词";ToggleButton {objectName:"showLocalVideoLyricsSetting";text:"显示歌词";checked:settingsBridge.values.showLocalVideoLyrics;onClicked:settingsBridge.setPreference("showLocalVideoLyrics",checked)}}
                        SettingsRow {label:"首次播放视频时展开";ToggleButton {objectName:"autoExpandVideoSetting";text:"启用";checked:settingsBridge.values.autoExpandVideo;onClicked:settingsBridge.setPreference("autoExpandVideo",checked)}}
                        SettingsRow {label:"视频黑色留边";ToggleButton {objectName:"videoBlackBarsSetting";text:"启用";checked:settingsBridge.values.videoBlackBars;onClicked:settingsBridge.setPreference("videoBlackBars",checked)}}
                        SettingsRow {label:"播放进度记忆";ToggleButton {objectName:"rememberPositionSetting";text:"启用";checked:settingsBridge.values.rememberPosition;onClicked:settingsBridge.setPreference("rememberPosition",checked)}}
                    }
                    SettingsGroup {title:"均衡器";objectName:"settingsEqualizerGroup"
                        SettingsRow {label:"参数均衡器"
                            ShellButton {
                                objectName: "openParametricEqualizer"
                                text: "编辑均衡器"
                                onClicked: page.equalizerRequested()
                            }
                            ToggleButton {
                                objectName: "toggleParametricEqualizer"
                                text: checked ? "已启动" : "已旁路"
                                checked: equalizerBridge.active.enabled
                                enabled: equalizerBridge.mediaAvailable && !equalizerBridge.hasUnsavedChanges
                                Accessible.name: "均衡器 · " + text
                                Accessible.description: "切换当前生效的均衡器配置"
                                onClicked: {
                                    if (!equalizerBridge.setActiveEnabled(checked))
                                        checked = Qt.binding(() => equalizerBridge.active.enabled)
                                }
                            }
                        }
                    }
                    SettingsGroup {
                        title: "VST3"
                        objectName: "settingsVst3EntryGroup"
                        visible: page.vst3 !== null && page.vst3.available
                        SettingsRow {
                            label: "效果链"
                            ShellButton {
                                objectName: "openVst3Settings"
                                text: "编辑效果链"
                                onClicked: page.vst3Requested()
                            }
                            ToggleButton {
                                objectName: "toggleVst3Chain"
                                text: checked ? "已启动" : "已旁路"
                                checked: page.vst3 !== null && page.vst3.hasPlugins && !page.vst3.chainBypassed
                                enabled: page.vst3 !== null && page.vst3.hasPlugins
                                Accessible.name: "VST3 · " + text
                                onClicked: page.vst3.setChainBypassed(!checked)
                            }
                        }
                    }
                    SettingsGroup {
                        title: "MIDI"
                        objectName: "settingsMidiEntryGroup"
                        SettingsRow {
                            label: "音色与合成"
                            description: settingsBridge.midiSoundFontStatus ||
                                (settingsBridge.midiSoundFontRestartRequired ? "已保存，下次启动生效" : "")
                            ShellButton {
                                objectName: "openMidiSettings"
                                text: "打开 MIDI 设置"
                                onClicked: page.midiRequested()
                            }
                            ShellButton {
                                objectName: "quickMidiSoundFont"
                                text: settingsBridge.midiSoundFontBusy ? "正在导入…" : "导入音色库"
                                enabled: !settingsBridge.midiSoundFontBusy
                                onClicked: page.midiImportRequested()
                            }
                        }
                    }
            }
            SettingsCard {title:"下载与缓存";objectName:"settingsStorageCard"
                    SettingsGroup {
                        title:"目录";objectName:"dataRootRow"
                        DirectoryRow {
                            objectName: "musicDirectoryRow"
                            label: "本地音乐目录"
                            folderPath: onlineDownloads.musicDirectory
                            pathObjectName: "dataRootText"
                            ShellButton {
                                objectName: "openDataRoot"
                                text: "打开"
                                Accessible.name: "打开本地音乐目录"
                                onClicked: onlineDownloads.openMusicDirectory()
                            }
                            ShellButton {
                                objectName: "changeMusicDirectory"
                                text: "更改"
                                Accessible.name: "更改本地音乐目录"
                                onClicked: page.chooseStorageFolder(true)
                            }
                        }
                        DirectoryRow {
                            objectName: "downloadDirectoryRow"
                            label: "下载目录"
                            folderPath: onlineDownloads.downloadDirectory
                            pathObjectName: "downloadDirectoryText"
                            ShellButton {
                                objectName: "openDownloadDirectory"
                                text: "打开"
                                Accessible.name: "打开下载目录"
                                onClicked: onlineDownloads.openDownloadDirectory()
                            }
                            ShellButton {
                                objectName: "changeDownloadDirectory"
                                text: "更改"
                                Accessible.name: "更改下载目录"
                                enabled: !onlineDownloads.downloadDirectoryLocked
                                onClicked: page.chooseStorageFolder(false)
                            }
                        }
                        FolderDialog {
                            id:storageFolderPicker
                            property bool music:false
                            title:music?"选择本地音乐目录":"选择下载目录"
                            onAccepted:{
                                if(music)onlineDownloads.setMusicDirectory(selectedFolder)
                                else onlineDownloads.setDownloadDirectory(selectedFolder)
                            }
                        }
                    }
                    SettingsGroup {
                        id: cacheGroup
                        title: "缓存"
                        objectName: "settingsCacheGroup"
                        property string cleanupStatus
                        DirectoryRow {
                            objectName: "cacheDirectoryRow"
                            label: "缓存位置"
                            folderPath: settingsBridge.cacheRoot
                            pathObjectName: "cacheRootText"
                            ShellButton {
                                objectName: "openCacheDirectory"
                                text: "打开缓存目录"
                                onClicked: settingsBridge.openCacheRoot()
                            }
                        }
                        SettingsRow {label:"缓存占用上限"
                            SettingsNumber {objectName:"cacheLimitSetting";controlPrefix:"cacheLimit";suffix:" MB";from:256;to:40960;stepSize:256;value:settingsBridge.values.cacheLimitMB;onValueModified:settingsBridge.setPreference("cacheLimitMB",value)}
                        }
                        DirectoryRow {
                            objectName: "legacyCacheDirectoryRow"
                            label: "原有缓存位置"
                            visible: settingsBridge.legacyCacheRoot.length > 0
                            folderPath: settingsBridge.legacyCacheRoot
                            pathObjectName: "legacyCacheRootText"
                            ShellButton {
                                objectName: "clearLegacyCache"
                                text: "清理旧缓存"
                                onClicked: cacheGroup.cleanupStatus = settingsBridge.clearLegacyCache()
                            }
                        }
                        UiText {
                            objectName: "legacyCacheCleanupStatus"
                            Layout.fillWidth: true
                            visible: text.length > 0
                            text: cacheGroup.cleanupStatus
                            wrapMode: Text.Wrap
                            color: Theme.secondary
                            Accessible.role: Accessible.StaticText
                        }
                    }
                    SettingsGroup {title:"下载";objectName:"settingsDownloadGroup"
                        SettingsRow {
                            id: videoDownloadRow
                            objectName: "videoDownloadMode"
                            label: "视频下载"
                            optionLabels: ["只音频", "音视频"]
                            ChoiceBox {
                                objectName: "videoDownloadModeDropdown"
                                visible: !videoDownloadRow.optionsInline
                                width: Math.min(260, parent.width)
                                model: videoDownloadRow.optionLabels
                                currentIndex: settingsBridge.values.videoDownloadMode
                                Accessible.name: "视频下载"
                                onActivated: index => settingsBridge.setPreference("videoDownloadMode", index)
                            }
                            Repeater {
                                model: videoDownloadRow.optionLabels
                                ShellButton {
                                    id: modeButton
                                    required property int index
                                    required property string modelData
                                    objectName: "videoDownloadModeOption-" + index
                                    visible: videoDownloadRow.optionsInline
                                    text: modelData
                                    primary: settingsBridge.values.videoDownloadMode === index
                                    Accessible.role: Accessible.RadioButton
                                    Accessible.checkable: true
                                    Accessible.checked: modeButton.primary
                                    onClicked: settingsBridge.setPreference("videoDownloadMode", index)
                                }
                            }
                        }
                        SettingsRow {label:"自动转换为公有格式"
                            ToggleButton {
                                objectName:"automaticDownloadConversion";text:checked?"已开启":"已关闭"
                                checked:settingsBridge.values.automaticDownloadConversion
                                onClicked:settingsBridge.setPreference("automaticDownloadConversion",checked)
                            }
                        }
                        SettingsRow {label:"下载后自动导入本地"
                            ToggleButton {
                                objectName:"automaticDownloadImport";text:checked?"已开启":"已关闭"
                                checked:settingsBridge.values.automaticDownloadImport
                                onClicked:settingsBridge.setPreference("automaticDownloadImport",checked)
                            }
                        }
                    }
                    SettingsGroup {title:"格式";objectName:"settingsFormatGroup"
                        SettingsRow {label:"私有格式转换"
                            ShellButton {objectName:"openPrivateFormatConversion";text:"进入转换";onClicked:page.privateFormatConversionRequested()}
                        }
                    }
            }
            Rectangle {
                objectName:"settingsPlatformsCard"
                Layout.fillWidth:true;implicitHeight:platformCard.implicitHeight+36;radius:14;color:Theme.card
                ColumnLayout {
                    id:platformCard;anchors {left:parent.left;right:parent.right;top:parent.top;margins:18} spacing:8
                    RowLayout {
                        Layout.fillWidth:true
                        UiText {Layout.fillWidth:true;text:"音乐平台";basePixelSize:22;font.weight:Font.DemiBold;color:Theme.text}
                        ShellButton {objectName:"manageMusicPlatforms";text:"管理音乐平台";onClicked:page.platformsRequested()}
                    }
                    UiText {Layout.fillWidth:true;text:"管理音乐与视频平台的账号。";wrapMode:Text.Wrap;color:Theme.secondary;basePixelSize:14}
                }
            }
            Rectangle {
                objectName:"settingsAiCard"
                Layout.fillWidth: true
                implicitHeight: aiCard.implicitHeight + 36
                radius: 14
                color: Theme.card
                ColumnLayout {
                    id: aiCard
                    anchors { left: parent.left; right: parent.right; top: parent.top; margins: 18 }
                    spacing: 8
                    RowLayout {
                        Layout.fillWidth: true
                        UiText { Layout.fillWidth: true; text: "AI 服务"; basePixelSize: 22; font.weight: Font.DemiBold; color: Theme.text }
                        ShellButton { objectName: "openAiServiceSettings"; text: "管理 AI 服务"; onClicked: page.aiRequested() }
                    }
                    UiText { Layout.fillWidth: true; text: "配置 DeepSeek、KIMI、Qwen 凭据、模型和歌词翻译。"; wrapMode: Text.Wrap; color: Theme.secondary; basePixelSize: 14 }
                }
            }
            ShortcutsPage { Layout.fillWidth: true }
            Rectangle {
                objectName: "settingsAboutCard"
                Layout.fillWidth: true
                implicitHeight: about.implicitHeight + 40
                radius: 14
                color: Theme.card
                ColumnLayout {
                    id: about
                    anchors { left: parent.left; right: parent.right; top: parent.top; margins: 20 }
                    spacing: 8
                    RowLayout{Layout.fillWidth:true;UiText { text: appBridge.version; color: Theme.text; basePixelSize: 22; font.weight: Font.DemiBold;Layout.fillWidth:true } ShellButton{objectName:"openVersionLog";text:"版本日志";flat:true;onClicked:page.versionLogRequested()}}
                    UiText { text: "为本地音乐留一个安静的位置。"; color: Theme.secondary; basePixelSize: 14 }
                }
            }
            UiText { Layout.fillWidth: true; visible:text.length>0; text: settingsBridge.status; wrapMode: Text.Wrap; color: Theme.accent; textFormat: Text.PlainText }
        }
    }
    LyricColorDialog {id:lyricColorEditor;parent:page.Overlay.overlay}
    Pages.FontDialog { id: fontDialog }
    DiscoveryActionsDialog {id:discoveryActions;parent:page.Overlay.overlay}
    SidebarEditor {id:sidebarEditor;parent:page.Overlay.overlay}
}
