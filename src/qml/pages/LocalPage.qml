import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Dialogs
import QtQuick.Window
import "../components"
import "../theme"
Item {
    id: page
    objectName: "localPage"
    property Item backdropSource:page
    signal expandPlayingRequested()
    signal lyricsRequested(var keys, bool missingOnly)
    signal importRequested(var anchor)
    signal bulkChanged(bool active, var keys)
    signal editRequested(string key, string name)
    signal queueLocateFailed(string message)
    property string queueLocateKey:""
    property string queueLocatePlaylist:""
    property int queueLocateTicks:0
    function locateQueueTrack(key){
        queueLocateKey=key;queueLocatePlaylist=libraryBridge.playlistId;queueLocateTicks=0
        search.close();libraryModel.clearFilters();queueLocateTimer.restart()
    }
    Timer {
        id:queueLocateTimer;interval:80;repeat:true
        onTriggered:{
            if(!page.visible||libraryBridge.playlistId!==page.queueLocatePlaylist){stop();page.queueLocateKey="";return}
            if(trackList.scrollToKey(page.queueLocateKey)){libraryModel.selectedId=page.queueLocateKey;page.queueLocateKey="";stop();return}
            page.queueLocateTicks++
            if(page.isCloud&&page.cloudSource.catalogLoading&&page.queueLocateTicks<250)return
            if(page.isCloud&&page.details.provider==="bilibili"&&bilibili.hasMore&&page.queueLocateTicks<250){bilibili.loadMore();return}
            const status=page.isCloud?page.cloudSource.status:""
            const detail=/失败|权限|登录|不可|删除|403|404/.test(status)?"："+status:""
            page.queueLocateFailed((page.isCloud?"无法在来源歌单中找到该歌曲，可能已被移除或无法访问":"该歌曲已不在来源歌单中")+detail)
            page.queueLocateKey="";stop()
        }
    }
    property bool optionsExpanded:false
    readonly property bool isFavorites:libraryBridge.playlistId==="-1"
    property real optionsReveal:optionsExpanded?1:0
    Behavior on optionsReveal { enabled:!(page.Window.window&&page.Window.window.widthSwitchActive);NumberAnimation { duration:settingsBridge.values.reduceMotion?0:300;easing.type:Easing.OutCubic } }
    property real playlistOptionsReveal:page.isPlaylist&&optionsExpanded?1:0
    Behavior on playlistOptionsReveal { enabled:!(page.Window.window&&page.Window.window.widthSwitchActive);NumberAnimation { duration:settingsBridge.values.reduceMotion?0:300;easing.type:Easing.OutCubic } }
    readonly property real filtersReveal:page.isPlaylist?playlistOptionsReveal:!listActions.wrapped?1:optionsReveal
    readonly property bool isPlaylist: Number(libraryBridge.playlistId)>0
    readonly property var details: libraryBridge.playlistDetails
    readonly property bool isCloud:!!details.cloud
    readonly property bool scrollPlaylistHeader:page.isPlaylist&&!settingsBridge.values.playlistHeaderAnimation
    readonly property var cloudSource:({qq:qqMusic,netease:onlineMusic,qishui:sodaMusic,kugou:kugouMusic,bilibili:bilibili})[details.provider]||onlineMusic
    function cloudSong(key){if(!isCloud)return ({});const id=String(Number(key)-(details.provider==="qq"?2000000000000:1000000000000));for(const value of cloudSource.songs)if(String(value.internalId||"")===String(key)||String(value.id)===id)return value;return ({})}
    function downloadableSong(key){
        const saved=libraryBridge.neteaseVideoEntry(key)
        return saved.id?saved:cloudSong(key)
    }
    readonly property string shownPlaylist: libraryBridge.playlistId
    onShownPlaylistChanged: { playlistHeader.collapsed=page.scrollPlaylistHeader;optionsExpanded=false;search.close();if(trackList)trackList.scrollToStart() }
    onScrollPlaylistHeaderChanged:{playlistHeader.collapsed=page.scrollPlaylistHeader;Qt.callLater(trackList.scrollToStart)}
    function handlePlaylistWheel(event) {
        if(!page.isPlaylist||!page.visible||page.scrollPlaylistHeader)return
        const delta=event.pixelDelta.y||event.angleDelta.y
        if(delta<0&&!playlistHeader.collapsed){playlistHeader.collapsed=true;event.accepted=true}
        else if(delta>0&&trackList.atScrollStart&&playlistHeader.collapsed){playlistHeader.collapsed=false;event.accepted=true}
    }
    function editMetadata(){description.text=page.details.description||"";tagText.text=(page.details.tags||[]).join(" / ");metadata.open()}
    function focusSearch(){search.open()}
    function clearBulk(){trackList.clearBulk()}
    function setBulkKeys(keys){trackList.checkedKeys=keys.slice();trackList.bulkChanged(true,keys)}
    function sizeText(bytes){return bytes>=1073741824?(bytes/1073741824).toFixed(2)+" GB":(bytes/1048576).toFixed(1)+" MB"}
    onVisibleChanged:if(!visible){clearBulk();optionsExpanded=false;search.close()}
    ColumnLayout {
        id:libraryLayout
        anchors.fill:parent
        anchors.leftMargin:Theme.pageMargin;anchors.rightMargin:Theme.pageMargin;anchors.topMargin:28;anchors.bottomMargin:0
        spacing:page.isPlaylist?16-8*Theme.layoutProgress:16
        RowLayout {
            Layout.fillWidth:true;Layout.bottomMargin:Theme.pageHeadingGap-libraryLayout.spacing;spacing:16
            Item {
                Layout.fillWidth:true;Layout.minimumWidth:0;Layout.preferredHeight:heading.implicitHeight
                UiText {id:heading;objectName:"libraryHeading";width:Math.min(implicitWidth,Math.max(0,parent.width-(page.isCloud?sourceLabel.width+12:0)));text:libraryBridge.playlistName;basePixelSize:28;font.weight:Font.DemiBold;color:Theme.text;elide:Text.ElideRight}
                UiText {id:sourceLabel;objectName:"cloudPlaylistSource";visible:page.isCloud;x:heading.width+12;y:(heading.height-height)/2;width:implicitWidth;text:({qq:"QQ 音乐",netease:"网易云音乐",qishui:"汽水音乐",kugou:"酷狗音乐",bilibili:"哔哩哔哩"})[page.details.provider]||"云端";textFormat:Text.PlainText;basePixelSize:12;color:Theme.secondary}
            }
            GlassSearch {
                id:search;objectName:"librarySearchControl";Layout.preferredWidth:36;Layout.preferredHeight:36
                backdrop:page.backdropSource;query:libraryModel.filterText
                onQueryEdited:value=>{page.clearBulk();libraryModel.filterText=value}
            }
            ShellButton { objectName:"importMusicButton";visible:libraryBridge.playlistId==="0";text:page.width<390?"导入":"导入音乐";Accessible.name:"导入音乐";symbol:"plus";onClicked:page.importRequested(this) }
        }
        UiText {
            objectName:"librarySummary";visible:!page.isPlaylist;Layout.fillWidth:true
            text:libraryModel.count+" 首歌曲 · "+page.sizeText(libraryModel.totalFileSize)+(page.isPlaylist?" · "+(page.details.plays||0)+" 次播放":" · 本地音乐资料库")
            color:Theme.secondary;basePixelSize: 14
        }
        Item {
            id:playlistExtrasSlot;Layout.fillWidth:true
            visible:!page.scrollPlaylistHeader
            Layout.preferredHeight:playlistExtras.implicitHeight
            ColumnLayout {
                id:playlistExtras;objectName:"playlistExtras"
                parent:page.scrollPlaylistHeader&&trackList.headerHost?trackList.headerHost:playlistExtrasSlot
                width:parent.width;height:implicitHeight
                spacing:libraryLayout.spacing
                PlaylistHeader {
                    id:playlistHeader;visible:page.isPlaylist
                    collapsed:page.scrollPlaylistHeader
                    Layout.fillWidth:true;Layout.preferredHeight:implicitHeight
                    details:page.details;playlistName:libraryBridge.playlistName;hasTracks:libraryModel.count>0
                    reorderEnabled:!page.isCloud && trackList.selectedKeys().length>0 && !libraryModel.filterText && !libraryModel.artistFilter && !libraryModel.albumFilter && libraryModel.sortKey===0 && !libraryModel.descending
                    onPlayRequested:libraryBridge.playAll()
                    onShuffleRequested:libraryBridge.shuffleAll()
                    onPlayModeRequested:mode=>{playbackBridge.setMode(mode);if(mode===3)libraryBridge.shuffleAll();else libraryBridge.playAll()}
                    onOptionsRequested:anchor=>playlistOptions.popup(anchor,0,anchor.height+6)
                    onMoveRequested:direction=>libraryBridge.moveTracksInPlaylist(trackList.selectedKeys(),direction)
                }
                Item {
                    id:listActions
                    readonly property real fullPlayWidth:fullPlayText.advanceWidth+58
                    readonly property real inlineWidth:fullPlayWidth+8+160+8+artistFilter.width+8+albumFilter.width+(findLyrics.visible?8+findLyrics.implicitWidth:0)
                    readonly property bool wrapped:Theme.compact||width<inlineWidth
                    visible:!page.isPlaylist||page.filtersReveal>0;Layout.fillWidth:true
                    Layout.preferredHeight:page.isPlaylist?secondaryOptions.implicitHeight*page.filtersReveal:Theme.controlHeight+(listActions.wrapped?(secondaryOptions.implicitHeight+10)*page.filtersReveal:0)
                    TextMetrics {id:fullPlayText;text:"播放全部";font:playAllAction.font}
                    Row {
                        id:primaryActions;visible:!page.isPlaylist;spacing:8
                        ShellButton {id:playAllAction;objectName:"playAllButton";text:listActions.wrapped&&listActions.width<listActions.fullPlayWidth+112+moreOptions.implicitWidth+16?"播放":"播放全部";Accessible.name:"播放全部";symbol:"play";primary:true;enabled:libraryModel.count>0;onClicked:libraryBridge.playAll()}
                        PlayModeButton {
                            width:Math.min(160,Math.max(80,listActions.width-playAllAction.width-(listActions.wrapped?moreOptions.width+16:8)))
                            enabled:libraryModel.count>0
                            onPlayRequested:mode=>{playbackBridge.setMode(mode);if(mode===3)libraryBridge.shuffleAll();else libraryBridge.playAll()}
                        }
                        ShellButton {id:moreOptions;objectName:"moreLibraryOptions";visible:listActions.wrapped;text:page.optionsExpanded?"收起选项":"更多选项";onClicked:page.optionsExpanded=!page.optionsExpanded}
                    }
                    Item {
                        objectName:"libraryFilterRow"
                        x:page.isPlaylist||listActions.wrapped?0:primaryActions.width+8;y:page.isPlaylist?0:listActions.wrapped?Theme.controlHeight+10:0
                        width:Math.max(0,parent.width-x);height:secondaryOptions.implicitHeight*(page.isPlaylist||listActions.wrapped?page.filtersReveal:1)
                        clip:true;opacity:page.filtersReveal;enabled:page.isPlaylist?page.optionsExpanded:!listActions.wrapped||page.optionsExpanded
                        Flow {
                            id:secondaryOptions;width:parent.width
                            y:page.isPlaylist||listActions.wrapped?-implicitHeight*(1-page.filtersReveal):0;spacing:8
                            ChoiceBox {
                                id:artistFilter;objectName:"artistFilter";width:Theme.compact?110:100
                                model:["全部歌手"].concat(libraryModel.artists)
                                currentIndex:Math.max(0,model.indexOf(libraryModel.artistFilter));displayText:libraryModel.artistFilter||"歌手"
                                onActivated:{page.clearBulk();libraryModel.artistFilter=currentIndex>0?currentText:""}
                            }
                            ChoiceBox {
                                id:albumFilter;objectName:"albumFilter";width:Theme.compact?110:100
                                model:["全部专辑"].concat(libraryModel.albums)
                                currentIndex:Math.max(0,model.indexOf(libraryModel.albumFilter));displayText:libraryModel.albumFilter||"专辑"
                                onActivated:{page.clearBulk();libraryModel.albumFilter=currentIndex>0?currentText:""}
                            }
                            ShellButton {id:findLyrics;objectName:"findMissingLyrics";visible:!page.isFavorites&&!page.isPlaylist;text:"查找缺失歌词";enabled:!Theme.compact&&libraryModel.count>0;onClicked:page.lyricsRequested(libraryBridge.visibleTrackKeys(),true)}
                            ShellButton {objectName:"collapsePlaylistFilters";visible:page.isPlaylist;text:"收起";onClicked:page.optionsExpanded=false}
                        }
                    }
                }
            }
        }
        TrackList {
            id:trackList;objectName:"libraryListContainer"
            Layout.fillWidth:true;Layout.fillHeight:true
            trackModel:libraryModel;selectedKey:libraryModel.selectedId;currentKey:playbackBridge.trackId
            cloudMode:page.isCloud;playlistMode:page.isPlaylist
            cloudProvider: page.isCloud ? page.details.provider || "" : ""
            showCloudSongMarkers: page.isPlaylist && (settingsBridge.values.cloudSongMarkScopes & (page.isCloud ? 2 : 4)) !== 0
            downloadAllowed:key=>page.isCloud||!!libraryBridge.neteaseVideoEntry(key).id
            scrollingHeader:page.scrollPlaylistHeader?playlistExtras:null
            downloadState:key=>{
                const song=page.downloadableSong(key)
                return !!song.id&&onlineDownloads.isDownloaded(song.provider||page.details.provider,song)
            }
            onDownloadRequested:key=>{
                const song=page.downloadableSong(key)
                if(!song.id)return
                const provider=song.provider||page.details.provider
                onlineDownloads.enqueue(provider,song,provider==="netease"&&song.video?onlineMusic.videoQuality:page.cloudSource.quality)
            }
            onEndReached:Qt.callLater(function(){if(page.visible&&page.isCloud&&page.details.provider==="bilibili")bilibili.loadMore()})
            statisticsMode:page.isPlaylist
            sourceColumn:page.isFavorites
            showFavoriteColumn:page.isPlaylist
                ?(settingsBridge.values.favoriteDisplayScopes&2)!==0
                :libraryBridge.playlistId==="0"&&(settingsBridge.values.favoriteDisplayScopes&1)!==0
            emptyHeading:page.isCloud?"没有找到歌曲":appBridge.trackCount===0?"音乐，从这里开始":"没有找到歌曲"
            emptyDescription:page.isCloud?"可调整筛选，或稍后重新打开歌单。":"导入你喜欢的音乐，开始慢慢听。"
            onSelected:key=>libraryModel.selectedId=key
            onPlayRequested:(key,keepPlaying)=>{
                libraryBridge.play(key,keepPlaying)
                if(keepPlaying)page.expandPlayingRequested()
            }
            onFavoriteRequested:key=>libraryBridge.toggleFavorite(key)
            onLyricsRequested:keys=>page.lyricsRequested(keys,false)
            onBulkChanged:(active,keys)=>page.bulkChanged(active,keys)
            onScrollYChanged:if(page.isPlaylist&&!page.scrollPlaylistHeader&&!trackList.atScrollStart)playlistHeader.collapsed=true
            onWheelRequested:event=>page.handlePlaylistWheel(event)
        }
    }
    WheelHandler {
        target:null;blocking:true;enabled:page.isPlaylist && page.visible&&!page.scrollPlaylistHeader
        onWheel:event=>{event.accepted=false;page.handlePlaylistWheel(event)}
    }
    RoundMenu {
        id:playlistOptions;objectName:"playlistOptionsMenu";parent:page.Overlay.overlay;width:Math.min(244,page.width-24)
        RoundMenuItem {objectName:"playlistEqualizerEntry";text:"歌单均衡器…";onTriggered:equalizerBridge.requestPlaylist(libraryBridge.playlistId)}
        RoundMenuItem {objectName:"playlistEditEntry";text:page.isCloud?"编辑备注/标记…":"编辑名称/图标/封面…";onTriggered:page.editRequested(libraryBridge.playlistId,libraryBridge.playlistName)}
        RoundMenuItem {objectName:"playlistMetadataEntry";text:"编辑标签/简介…";onTriggered:page.editMetadata()}
        RoundMenuItem {
            objectName:"qishuiPinnedExportPlaylist";text:"导出到安卓…"
            visible:page.isCloud&&page.details.provider==="qishui"
            enabled:!sodaMusic.catalogLoading&&sodaMusic.songs.length>0&&
                    String(page.details.remoteId||"")===String(sodaMusic.currentPlaylist.id||"")
            onTriggered:{qishuiPinnedTransfer.playlistId=String(page.details.remoteId);qishuiPinnedTransfer.open()}
        }
        RoundMenuItem {objectName:"playlistFilterEntry";text:"歌手/专辑查找";onTriggered:page.optionsExpanded=true}
        MenuSeparator{visible:playlistHeader.compactLayout}
        RoundMenuItem {objectName:"playlistMoveUp";visible:playlistHeader.compactLayout;text:"上移";enabled:playlistHeader.reorderEnabled;onTriggered:libraryBridge.moveTracksInPlaylist(trackList.selectedKeys(),-1)}
        RoundMenuItem {objectName:"playlistMoveDown";visible:playlistHeader.compactLayout;text:"下移";enabled:playlistHeader.reorderEnabled;onTriggered:libraryBridge.moveTracksInPlaylist(trackList.selectedKeys(),1)}
        MenuSeparator{}
        RoundMenuItem {objectName:"deletePlaylistEntry";text:"删除此歌单";destructive:true;onTriggered:playlistDeletion.review()}
    }
    ConfirmDialog {
        id:playlistDeletion;objectName:"playlistDeletionConfirmation"
        parent:page.Overlay.overlay;anchors.centerIn:parent;width:Math.min(420,parent.width-36)
        modal:true;title:"删除此歌单？";standardButtons:Dialog.Ok|Dialog.Cancel
        property string targetId:"0"
        property string targetName:""
        function review(){targetId=libraryBridge.playlistId;targetName=libraryBridge.playlistName;open()}
        contentItem:UiText {text:"确认删除“"+playlistDeletion.targetName+"”？\n"+(page.isCloud?"仅移出左侧列表，平台中的歌单和歌曲保留。":"只删除歌单及关联，音乐仍保留在曲库。");textFormat:Text.PlainText;wrapMode:Text.Wrap;color:Theme.text}
        onAccepted:libraryBridge.deletePlaylist(targetId)
    }
    FileDialog {
        id:qishuiPinnedTransfer;objectName:"qishuiPinnedExportDialog";title:"导出汽水歌单曲目（不含账户和音频）"
        property string playlistId:""
        fileMode:FileDialog.SaveFile;defaultSuffix:"json";nameFilters:["Relaxer 歌单 (*.json)"]
        onAccepted:{
            const error=sodaMusic.exportPlaylistTransfer(playlistId,selectedFile)
            qishuiExportStatus.message=error||"歌单文件已保存，可在安卓 Relaxer 导入"
            qishuiExportStatus.open()
        }
    }
    ConfirmDialog {
        id:qishuiExportStatus
        parent:page.Overlay.overlay;anchors.centerIn:parent;width:Math.min(460,parent.width-32)
        modal:true;title:"导出到安卓";standardButtons:Dialog.Ok
        property string message:""
        contentItem:UiText {text:qishuiExportStatus.message;wrapMode:Text.Wrap;textFormat:Text.PlainText}
    }
    ConfirmDialog {
        id:metadata;objectName:"playlistMetadataDialog";parent:page.Overlay.overlay;anchors.centerIn:parent;width:Math.min(460,parent.width-32);modal:true;title:"编辑标签/简介";standardButtons:Dialog.Ok|Dialog.Cancel
        contentItem:ColumnLayout {
            UiText {text:"标签（用 / 分隔）";color:Theme.secondary}
            EntryField {id:tagText;Layout.fillWidth:true}
            UiText {text:"歌单简介";color:Theme.secondary}
            EntryArea{id:description;objectName:"playlistDescriptionEdit";Layout.fillWidth:true;Layout.preferredHeight:100;wrapMode:Text.Wrap}
        }
        onAccepted:{libraryBridge.setPlaylistTags(libraryBridge.playlistId,tagText.text.split("/").map(t=>t.trim()).filter(t=>t.length));libraryBridge.setPlaylistDescription(libraryBridge.playlistId,description.text)}
    }
}
