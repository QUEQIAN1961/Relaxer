import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Dialogs
import QtQuick.Window
import QtQuick.Effects
import "../components"
import "../theme"

Item {
    id: page
    objectName: "profilePage"
    property bool firstFramePresented:false
    Connections {
        target:page.Window.window
        enabled:page.visible&&!page.firstFramePresented
        function onFrameSwapped(){page.firstFramePresented=true}
    }
    signal expandPlayingRequested()
    signal lyricsRequested(var keys)
    signal bulkChanged(bool active, var keys)
    property int avatarRevision: 0
    readonly property int compactHeaderThreshold: 620
    readonly property bool compactHeader: Theme.compact || width < compactHeaderThreshold
    property real widthTransitionProgress: 0
    property var widthTransition: null
    property real responsiveHeaderProgress: compactHeader ? 1 : 0
    readonly property real headerProgress: widthTransition
        ? interpolate(widthTransition.fromHeader, widthTransition.toHeader, widthTransitionProgress)
        : responsiveHeaderProgress
    Behavior on responsiveHeaderProgress {
        enabled: page.firstFramePresented && page.visible && !page.widthTransition
        NumberAnimation { duration: settingsBridge.values.reduceMotion ? 0 : 320; easing.type: Easing.OutCubic }
    }
    readonly property bool scrollProfileHeader: !settingsBridge.values.profileHeaderAnimation
    property bool statisticsExpanded: false
    property bool compactHeaderCollapsed: false
    readonly property real collapseTarget: !compactHeader && statisticsExpanded && !scrollProfileHeader ? 0 : 1
    readonly property real compactCollapseTarget: !scrollProfileHeader && compactHeaderCollapsed ? 1 : 0
    property real animatedCollapse: collapseTarget
    property real animatedCompactCollapse: compactCollapseTarget
    readonly property real collapseProgress: widthTransition
        ? interpolate(widthTransition.fromCollapse, collapseTarget, widthTransitionProgress)
        : animatedCollapse
    readonly property real compactCollapse: widthTransition
        ? interpolate(widthTransition.fromCompactCollapse, compactCollapseTarget, widthTransitionProgress)
        : animatedCompactCollapse
    function interpolate(from, to, progress) { return from + (to - from) * progress }
    function beginWidthTransition(targetWidth, targetNarrow) {
        const targetCompact = targetNarrow || targetWidth < compactHeaderThreshold
        const targetHeaderWidth = targetWidth - 2 * (targetNarrow ? Theme.compactPageMargin : Theme.widePageMargin)
        widthTransition = {
            fromHeader: headerProgress,
            toHeader: targetCompact ? 1 : 0,
            fromCollapse: collapseProgress,
            fromCompactCollapse: compactCollapse,
            wideWidth: targetCompact ? profileHeader.width : targetHeaderWidth,
            compactWidth: targetCompact ? targetHeaderWidth : profileHeader.width
        }
        if (targetCompact !== compactHeader) resetHeader()
    }
    function endWidthTransition() { widthTransition = null }
    function resetHeader() { statisticsExpanded = false; compactHeaderCollapsed = false }
    onVisibleChanged: { if (!visible) trackList.clearBulk(); resetHeader() }
    onCompactHeaderChanged: if (!widthTransition) resetHeader()
    onScrollProfileHeaderChanged: {
        resetHeader()
        if (trackList) Qt.callLater(trackList.scrollToStart)
    }
    readonly property var checkedKeys: trackList.checkedKeys
    readonly property bool bulkMode: trackList.bulkMode
    function setBulkKeys(keys) { trackList.checkedKeys=keys.slice(); trackList.bulkChanged(true,keys) }
    function clearBulk() { trackList.clearBulk() }
    function handleStatisticsWheel(event) {
        if (!visible || scrollProfileHeader) return
        const delta = event.pixelDelta.y || event.angleDelta.y
        const collapsed = compactHeader ? compactHeaderCollapsed : !statisticsExpanded
        if ((delta < 0 && !collapsed) || (delta > 0 && trackList.atScrollStart && collapsed)) {
            if (compactHeader) compactHeaderCollapsed = delta < 0
            else statisticsExpanded = delta > 0
            event.accepted = true
        }
    }
    function heardText(ms) {
        if(Theme.compact)return (Math.max(0,Number(ms)||0)/3600000).toFixed(1).replace(/\.0$/,"")+"h"
        const minutes = Math.floor(Math.max(0, ms || 0) / 60000)
        return minutes >= 60 ? Math.floor(minutes / 60) + " 小时 " + minutes % 60 + " 分" : minutes + " 分钟"
    }
    function selectTab(scope) {
        trackList.clearBulk()
        libraryBridge.openPlaylist(scope)
    }
    function openProfileEditor(){
        nickname.text=libraryBridge.profile.nickname||""
        description.text=libraryBridge.profile.description||""
        profileEditor.pendingAvatar="";editError.text="";profileEditor.open()
    }
    Behavior on animatedCollapse {
        enabled: page.firstFramePresented && page.visible && !page.scrollProfileHeader && !page.widthTransition
        NumberAnimation { duration: settingsBridge.values.reduceMotion ? 0 : 320; easing.type: Easing.InOutCubic }
    }
    Behavior on animatedCompactCollapse {
        enabled: page.firstFramePresented && page.visible && !page.scrollProfileHeader && page.compactHeader && !page.widthTransition
        NumberAnimation { duration: settingsBridge.values.reduceMotion ? 0 : 180; easing.type: Easing.OutCubic }
    }
    ColumnLayout {
        anchors.fill: parent
        anchors.leftMargin: Theme.pageMargin; anchors.topMargin: 28; anchors.rightMargin: Theme.pageMargin; anchors.bottomMargin: 0
        spacing: 20
        UiText { text: "个人"; color: Theme.text; basePixelSize: 28; font.weight: Font.DemiBold }
        Item {
            id: profileHeaderSlot
            Layout.fillWidth: true
            visible: !page.scrollProfileHeader
            Layout.preferredHeight: profileHeader.implicitHeight
            Item {
                id: profileHeader
                objectName: "profileHeader"
                parent: page.scrollProfileHeader && trackList.headerHost ? trackList.headerHost : profileHeaderSlot
                width: parent.width
                height: implicitHeight
                readonly property real compactStatisticsTop: identity.y + identity.height + 20
                readonly property real compactIdentityCollapse: page.compactCollapse * page.headerProgress
                readonly property real tabsProgress: compactIdentityCollapse * Theme.layoutProgress
                readonly property bool rearrangingStatistics: !!page.widthTransition
                    && page.widthTransition.fromHeader !== page.widthTransition.toHeader
                readonly property real wideStatisticsWidth: rearrangingStatistics ? page.widthTransition.wideWidth : width
                readonly property real compactStatisticsWidth: rearrangingStatistics ? page.widthTransition.compactWidth : width
                readonly property real expandedCellWidth: (wideStatisticsWidth - 40) / 3
                readonly property real compactCellWidth: (compactStatisticsWidth - 24) / 3
                function statisticX(index) {
                    const wideX = page.interpolate(index * (expandedCellWidth + 20),
                        wideStatisticsWidth - profileTabs.stackedWidth - 238, page.collapseProgress)
                    return page.interpolate(wideX, index * (compactCellWidth + 12), page.headerProgress)
                }
                function statisticY(index, compactTop) {
                    const wideY = identity.y + page.interpolate(96, 5 + index * 24, page.collapseProgress)
                    const progress = page.headerProgress
                    // Open a gap below the biography while the columns spread out.
                    const drop = 48 * progress * (1 - progress) * page.collapseProgress
                    return page.interpolate(wideY, compactTop, progress) + drop
                }
                implicitHeight: Math.max(identity.height,
                    (192 - 112 * page.collapseProgress) * (1 - page.headerProgress)
                    + (identity.height + 56 * (1 - page.compactCollapse)) * page.headerProgress)
                    + (page.scrollProfileHeader ? 16 : 0)
                Item {
                    id:identity;objectName:"profileIdentity"
                    y: page.scrollProfileHeader ? 8 : 0
                    readonly property real biographyRight: {
                        const right = profileHeader.width - profileTabs.stackedWidth - 18
                        if (page.headerProgress === 1) return right
                        const biographyBottom = y + descriptionTop + 2 * biographyMetrics.lineSpacing
                            + Math.max(0, profileTabs.height - 16 - nameRowHeight) / 2
                        const minimumStatisticsTop = y + Math.max(nameRowHeight, profileTabs.height - 16) + 20
                        let limit = right
                        for (let index = 0; index < 3; ++index) {
                            if (profileHeader.statisticY(index, minimumStatisticsTop) < biographyBottom)
                                limit = Math.min(limit, profileHeader.statisticX(index) - 18)
                        }
                        return limit
                    }
                    readonly property real nameRowWidth: Math.max(0, profileHeader.width - profileTabs.width - 18
                        - 238 * page.collapseProgress * (1 - page.headerProgress))
                    width: nameRowWidth
                    readonly property real expandedAvatarSize: 76 - 20 * page.headerProgress
                    readonly property real collapsedAvatarSize: 76 - 40 * page.headerProgress
                    readonly property real avatarSize: expandedAvatarSize - 20 * profileHeader.compactIdentityCollapse
                    readonly property real nameRowHeight: avatarSize
                        + Math.max(0, profileTabs.buttonHeight - avatarSize) * profileHeader.tabsProgress
                    readonly property real descriptionTop: page.interpolate(48, 34, page.headerProgress)
                    readonly property real contentHeight: Math.max(nameRowHeight,
                        (descriptionTop + biography.implicitHeight) * (1 - profileHeader.compactIdentityCollapse))
                    readonly property real contentInset:(height-contentHeight)/2
                    height:Math.max(contentHeight,profileTabs.height-16)
                    Accessible.role:Accessible.Button;Accessible.name:"编辑个人资料";activeFocusOnTab:true
                    Keys.onReturnPressed:page.openProfileEditor()
                    Keys.onSpacePressed:page.openProfileEditor()
                    Loader {
                        anchors.fill:parent;anchors.margins:-8;active:identityMouse.containsMouse&&!Theme.customHighlights
                        sourceComponent:RectangularShadow {radius:12;blur:10;offset:Qt.vector2d(0,2);color:Qt.rgba(0,0,0,Theme.dark?.28:.12)}
                    }
                    HighlightSurface {anchors.fill:parent;anchors.margins:-8;radius:12;hovered:identityMouse.containsMouse}
                    ProfileAvatar {
                        objectName:"profileAvatar";y:identity.contentInset+(identity.nameRowHeight-height)/2
                        width:identity.avatarSize;height:width;resolution:512;
                        file:libraryBridge.profile.avatar||"";seed:libraryBridge.profile.nickname||"Relaxer Listener";revision:String(page.avatarRevision)
                    }
                    UiText {
                        objectName:"profileName";x:96-24*page.headerProgress-20*profileHeader.compactIdentityCollapse
                        y: identity.contentInset + 4
                            + ((identity.nameRowHeight - implicitHeight) / 2 - 4) * profileHeader.tabsProgress
                        width: Math.max(0, identity.nameRowWidth - x)
                        text:libraryBridge.profile.nickname||"Relaxer Listener";textFormat:Text.PlainText
                        basePixelSize:22;font.weight:Font.DemiBold;color:Theme.text;elide:Text.ElideRight
                    }
                    UiText {
                        id:biography;objectName:"profileDescription";x:96-24*page.headerProgress;y:identity.descriptionTop+identity.contentInset
                        opacity: 1 - profileHeader.compactIdentityCollapse
                        visible: opacity > 0
                        width: Math.max(0, Math.min(page.interpolate(325, profileHeader.width, page.headerProgress),
                            identity.biographyRight - x))
                        text:libraryBridge.profile.description||"";textFormat:Text.PlainText;basePixelSize:14;color:Theme.secondary
                        wrapMode:Text.Wrap;maximumLineCount:2;elide:Text.ElideRight
                        HintBubble {visible:identityMouse.containsMouse&&biography.truncated;text:biography.text}
                    }
                    FontMetrics { id: biographyMetrics; font: biography.font }
                    MouseArea {id:identityMouse;objectName:"profileIdentityMouse";anchors.fill:parent;acceptedButtons:Qt.LeftButton;hoverEnabled:true;cursorShape:Qt.PointingHandCursor;onDoubleClicked:page.openProfileEditor()}
                }
                Item {
                    id: profileTabs
                    objectName: "profileTabs"
                    readonly property real gap: 6
                    readonly property real stackedWidth: Math.max(recentTab.width, mostPlayedTab.width)
                    readonly property real buttonHeight: Math.max(recentTab.height, mostPlayedTab.height)
                    readonly property real progress: profileHeader.tabsProgress
                    readonly property real stackedHeight: buttonHeight + recentTab.height + gap
                    readonly property real stackedOffset: (recentTab.height + gap) * (1 - progress)
                    readonly property real expandedY: (Math.max(identity.expandedAvatarSize,
                        identity.descriptionTop + biography.implicitHeight, stackedHeight - 16) - stackedHeight) / 2
                    readonly property real collapsedY: Math.max(0, identity.collapsedAvatarSize - buttonHeight) / 2
                    anchors.right: parent.right
                    width: stackedWidth + (Math.min(recentTab.width, mostPlayedTab.width) + gap) * progress
                    height: buttonHeight + stackedOffset
                    y: identity.y + (identity.height - height) / 2 * (1 - Theme.layoutProgress)
                        + (expandedY + (collapsedY - expandedY) * progress) * Theme.layoutProgress
                    ShellButton {
                        id: recentTab
                        objectName: "profileRecent"
                        x: parent.width - width - (mostPlayedTab.width + profileTabs.gap) * profileTabs.progress
                        text: "最近播放"
                        primary: libraryBridge.playlistId !== "-3"
                        z: primary ? 1 : 0
                        onClicked: page.selectTab("-2")
                    }
                    ShellButton {
                        id: mostPlayedTab
                        objectName: "profileFrequent"
                        anchors.right: parent.right
                        y: profileTabs.stackedOffset
                        text: "最多播放"
                        primary: libraryBridge.playlistId === "-3"
                        z: primary ? 1 : 0
                        onClicked: page.selectTab("-3")
                    }
                }
                Repeater {
                    model: ["歌曲数量", "累计循环", "累计时长"]
                    delegate: Item {
                        required property int index
                        required property string modelData
                        readonly property real progress: page.collapseProgress
                        objectName:"profileStatisticCell-"+index
                        opacity: 1 - profileHeader.compactIdentityCollapse
                        visible: opacity > 0
                        x: profileHeader.statisticX(index)
                        y: profileHeader.statisticY(index, profileHeader.compactStatisticsTop)
                        width: (profileHeader.expandedCellWidth*(1-progress)+220*progress)*(1-page.headerProgress)
                            + profileHeader.compactCellWidth*page.headerProgress
                        height:(96*(1-progress)+22*progress)*(1-page.headerProgress)+28*page.headerProgress
                        Rectangle { anchors.fill: parent; radius: 14; color: Theme.card; opacity: 1 - parent.progress }
                        UiText {
                            id:statCaption;objectName:"profileStatisticCaption-"+index
                            x:22*(1-parent.progress)*(1-page.headerProgress)
                            y:60*(1-parent.progress)*(1-page.headerProgress)+(parent.height-implicitHeight)/2*page.headerProgress
                            width:Math.min(implicitWidth,Math.max(0,parent.width-30))
                            text: modelData + (parent.progress > .5 ? "：" : "")
                            color:Theme.secondary;basePixelSize:14-page.headerProgress;elide:Text.ElideRight
                        }
                        UiText {
                            objectName:"profileStatistic"
                            x:(22*(1-parent.progress)+108*parent.progress)*(1-page.headerProgress)+(statCaption.width+4)*page.headerProgress
                            y:18*(1-parent.progress)*(1-page.headerProgress)+(parent.height-implicitHeight)/2*page.headerProgress
                            width:Math.max(0,parent.width-x-10*(1-page.headerProgress))
                            text: index === 0 ? String(libraryBridge.statistics.trackCount || 0)
                                : index === 1 ? String(libraryBridge.statistics.totalPlays || 0)
                                : page.heardText(libraryBridge.statistics.totalHeard)
                            textFormat: Text.PlainText
                            color: Theme.text; basePixelSize: 28 - 16 * parent.progress; font.weight: parent.progress < .5 ? Font.Bold : Font.Normal
                            elide: Text.ElideRight
                        }
                    }
                }
            }
        }
        TrackList {
            id: trackList; objectName: "recentTable"
            scrollingHeader: page.scrollProfileHeader ? profileHeader : null
            showCloudSongMarkers: (settingsBridge.values.cloudSongMarkScopes & 1) !== 0
            Layout.fillWidth: true; Layout.fillHeight: true; Layout.minimumHeight: 80
            trackModel: libraryModel; selectedKey: libraryModel.selectedId; currentKey: playbackBridge.trackId
            statisticsMode: true
            columnSortingEnabled: false
            showFavoriteColumn:(settingsBridge.values.favoriteDisplayScopes&1)!==0
            emptyHeading: libraryBridge.playlistId === "-3" ? "还没有播放次数记录" : "还没有最近播放记录"
            emptyDescription: "从本地音乐或歌单开始播放，听过的歌曲会出现在这里。"
            onScrollYChanged: if (!page.scrollProfileHeader && !trackList.atScrollStart) {
                page.statisticsExpanded = false
                if (page.compactHeader) page.compactHeaderCollapsed = true
            }
            onWheelRequested:event=>page.handleStatisticsWheel(event)
            onSelected: key => libraryModel.selectedId = key
            onPlayRequested:(key,keepPlaying)=>{
                libraryBridge.play(key,keepPlaying)
                if(keepPlaying)page.expandPlayingRequested()
            }
            onFavoriteRequested: key => libraryBridge.toggleFavorite(key)
            onLyricsRequested: keys => page.lyricsRequested(keys)
            onBulkChanged: (active, keys) => page.bulkChanged(active, keys)
        }
    }
    WheelHandler {
        target:null;blocking:true;enabled:!page.scrollProfileHeader&&page.visible
        onWheel:event=>{event.accepted=false;page.handleStatisticsWheel(event)}
    }
    DragHandler {
        target:null;enabled:!page.scrollProfileHeader&&page.visible;xAxis.enabled:false
        onActiveTranslationChanged: if (activeTranslation.y > 48 && trackList.atScrollStart) {
            if (page.compactHeader) page.compactHeaderCollapsed = false
            else page.statisticsExpanded = true
        }
    }
    FileDialog {
        id: avatarPicker; objectName: "profileAvatarDialog"; title: "选择头像"; fileMode: FileDialog.OpenFile
        nameFilters: ["图片 (*.png *.jpg *.jpeg *.webp)"]
        onAccepted:profileEditor.pendingAvatar=selectedFile
    }
    ConfirmDialog {
        id:profileEditor;objectName:"profileEditDialog";parent:page.Overlay.overlay
        property url pendingAvatar:""
        anchors.centerIn:parent;width:Math.min(600,parent.width-32);height:Math.min(340,parent.height-32)
        padding:0;modal:true;title:"编辑个人资料";header:null;footer:null
        function save(){
            if(!libraryBridge.saveProfile(nickname.text,description.text)){editError.text=libraryBridge.error;return}
            if(String(pendingAvatar).length){if(!libraryBridge.setProfileAvatar(pendingAvatar)){editError.text=libraryBridge.error;return}++page.avatarRevision}
            accept()
        }
        contentItem:Item {
            Item {
                id:avatarRegion;objectName:"profileEditorAvatarRegion";width:parent.width*.35;height:parent.height
                Button {
                    objectName:"profileChooseAvatar";anchors.fill:parent;hoverEnabled:true;Accessible.name:"更换头像"
                    background:Rectangle {radius:12;color:parent.hovered?Theme.hover:Theme.panel;Rectangle {anchors.right:parent.right;width:12;height:parent.height;color:parent.color}}
                    contentItem:Item {
                        ProfileAvatar {
                            objectName:"profileEditorAvatar";anchors.centerIn:parent;width:Math.max(32,Math.min(parent.width-28,180));height:width
                            file:String(profileEditor.pendingAvatar).length?profileEditor.pendingAvatar:libraryBridge.profile.avatar||"";seed:nickname.text||"Relaxer Listener"
                            revision:String(page.avatarRevision);resolution:512;
                        }
                        UiText {anchors.horizontalCenter:parent.horizontalCenter;anchors.bottom:parent.bottom;anchors.bottomMargin:20;text:"更换头像";basePixelSize:13;color:Theme.secondary}
                    }
                    onClicked:avatarPicker.open()
                }
            }
            Item {
                id:nameRegion;objectName:"profileEditorNameRegion";x:avatarRegion.width;width:parent.width-x;height:parent.height*.35
                EntryField {
                    id:nickname;objectName:"profileNicknameEdit";anchors.fill:parent;maximumLength:60;placeholderText:"用户名";selectByMouse:true
                    leftPadding:18;rightPadding:18;verticalAlignment:Text.AlignVCenter;font.pixelSize:20;background:null;onAccepted:profileEditor.save()
                }
            }
            Item {
                id:descriptionRegion;objectName:"profileEditorDescriptionRegion";x:avatarRegion.width;y:nameRegion.height;width:parent.width-x;height:parent.height-y
                ScrollView {
                    id:descriptionScroll;anchors.left:parent.left;anchors.right:parent.right;anchors.top:parent.top;anchors.bottom:editError.visible?editError.top:editorActions.top;anchors.bottomMargin:8
                    contentWidth:availableWidth;clip:true
                    EntryArea {id:description;objectName:"profileDescriptionEdit";width:descriptionScroll.availableWidth;height:Math.max(implicitHeight,descriptionScroll.availableHeight);placeholderText:"简介";textFormat:TextEdit.PlainText;wrapMode:TextEdit.Wrap;leftPadding:18;rightPadding:18;background:null}
                }
                UiText {id:editError;anchors.left:parent.left;anchors.right:parent.right;anchors.margins:18;anchors.bottom:editorActions.top;anchors.bottomMargin:8;visible:text.length>0;color:Theme.accent;basePixelSize:12;wrapMode:Text.Wrap}
                Row {
                    id:editorActions;anchors.right:parent.right;anchors.bottom:parent.bottom;anchors.margins:14;spacing:8
                    ShellButton {objectName:"profileCancel";text:"取消";onClicked:profileEditor.reject()}
                    ShellButton {objectName:"profileSave";text:"保存";primary:true;onClicked:profileEditor.save()}
                }
            }
            Rectangle {x:avatarRegion.width;width:1;height:parent.height;color:Theme.border}
            Rectangle {x:avatarRegion.width;y:nameRegion.height;width:parent.width-x;height:1;color:Theme.border}
        }
    }
}
