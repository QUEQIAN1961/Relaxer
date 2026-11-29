import QtQuick
import QtQuick.Layouts
import "../theme"
Rectangle {
    id:card
    property string title
    property Component headingActions
    property bool fillHeadingActions: false
    default property alias rows:body.data
    Layout.fillWidth:true
    implicitHeight:body.implicitHeight+40
    radius:14;color:Theme.card
    ColumnLayout {
        id:body;anchors {left:parent.left;right:parent.right;top:parent.top;margins:20}
        spacing:16
        RowLayout {
            Layout.fillWidth: true
            spacing: 8
            UiText {
                Layout.fillWidth: !card.fillHeadingActions
                Layout.minimumWidth: 0
                text: card.title
                basePixelSize: 22
                font.weight: Font.DemiBold
                elide: Text.ElideRight
            }
            Loader {
                Layout.fillWidth: card.fillHeadingActions
                Layout.minimumWidth: 0
                visible: item !== null
                sourceComponent: card.headingActions
            }
        }
    }
}
