import QtQuick
import QtQuick.Layouts
import "../theme"

GridLayout {
    id: header
    required property string title
    required property string backButtonName
    property string headingName: ""
    property string backText: "返回设置"
    property bool wrapActions: false
    readonly property font headingFont: heading.font
    readonly property bool wrapped: wrapActions && width < heading.implicitWidth * 20 / 28 + toolbar.implicitWidth + columnSpacing
    default property alias actions: accessory.data
    signal backRequested()

    Layout.fillWidth: true
    columns: 2
    columnSpacing: 8
    rowSpacing: 6

    UiText {
        id: heading
        objectName: header.headingName
        Layout.columnSpan: header.wrapped ? 2 : 1
        Layout.fillWidth: true
        Layout.fillHeight: !header.wrapped
        Layout.minimumWidth: 0
        Layout.alignment: Qt.AlignVCenter
        text: header.title
        basePixelSize: 28
        font.weight: Font.DemiBold
        fontSizeMode: Text.HorizontalFit
        minimumPixelSize: Math.round(20 * Theme.fontScale)
        verticalAlignment: Text.AlignVCenter
        elide: Text.ElideRight
    }
    RowLayout {
        id: toolbar
        Layout.columnSpan: header.wrapped ? 2 : 1
        Layout.alignment: Qt.AlignRight | Qt.AlignVCenter
        spacing: 8
        RowLayout {
            id: accessory
            visible: children.length > 0
            spacing: 8
        }
        ShellButton {
            objectName: header.backButtonName
            text: header.backText
            flat: true
            onClicked: header.backRequested()
        }
    }
}
