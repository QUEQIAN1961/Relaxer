import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import "../components"
import "../theme"

Item {
    id: page
    required property string title
    required property Component form
    signal backRequested()

    function canUnloadPage() {
        return !body.item || !body.item.dialogVisible
    }

    function savePageState() {
        return {y: scroll.contentItem ? scroll.contentItem.contentY : 0}
    }

    function restorePageState(state) {
        Qt.callLater(function() {
            const view = scroll.contentItem
            if (view)
                view.contentY = Math.max(0, Math.min(state.y, view.contentHeight - view.height))
        })
    }

    ColumnLayout {
        anchors.fill: parent
        anchors.leftMargin: Theme.pageMargin
        anchors.rightMargin: Theme.pageMargin
        anchors.topMargin: 28
        anchors.bottomMargin: 16
        spacing: 14

        AudioSettingsHeader {
            title: page.title
            backButtonName: page.objectName + "Back"
            onBackRequested: page.backRequested()
        }
        ScrollView {
            id: scroll
            objectName: page.objectName + "Scroll"
            Layout.fillWidth: true
            Layout.fillHeight: true
            contentWidth: availableWidth
            contentHeight: body.implicitHeight
            clip: true
            ScrollBar.horizontal.policy: ScrollBar.AlwaysOff
            SmoothWheelHandler { flickable: scroll.contentItem as Flickable }

            Loader {
                id: body
                width: scroll.availableWidth
                sourceComponent: page.form
            }
        }
    }
}
