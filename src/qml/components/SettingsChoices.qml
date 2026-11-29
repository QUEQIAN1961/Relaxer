import QtQuick
import QtQuick.Controls
import "../theme"

Item {
    id: choices
    property var model: []
    property string textRole: ""
    property string placeholderText: "请选择"
    property int currentIndex: -1
    property int maximumTileRows: 2
    property int tilePadding: 9
    readonly property int count: model.length
    readonly property string currentText: currentIndex >= 0 && currentIndex < count ? label(model[currentIndex]) : ""
    readonly property bool tiled: tileRows > 0
    signal activated(int index)

    readonly property int gap: 6
    readonly property int tileRows: {
        if (count < 1 || count > 8 || width <= 0 || !tiles)
            return 0
        let rows = 1
        let usedWidth = 0
        for (const child of tiles.children) {
            if (child === tileRepeater)
                continue
            const tileWidth = child.width
            if (tileWidth > width)
                return 0
            if (usedWidth && usedWidth + gap + tileWidth > width) {
                if (++rows > maximumTileRows)
                    return 0
                usedWidth = 0
            }
            usedWidth += (usedWidth ? gap : 0) + tileWidth
        }
        return usedWidth ? rows : 0
    }

    implicitWidth: Math.round(240 * Theme.fontScale)
    implicitHeight: tiled ? tileRows * Theme.controlHeight + (tileRows - 1) * gap : Theme.controlHeight
    Accessible.role: Accessible.Grouping

    function label(entry) {
        return textRole.length ? String(entry[textRole]) : String(entry)
    }

    onTiledChanged: if (tiled && dropdown && dropdown.popup && dropdown.popup.visible) dropdown.popup.close()

    ChoiceBox {
        id: dropdown
        objectName: choices.objectName + "Dropdown"
        anchors.fill: parent
        visible: !choices.tiled
        model: choices.model
        textRole: choices.textRole
        currentIndex: choices.currentIndex
        displayText: choices.currentText || choices.placeholderText
        Accessible.name: choices.Accessible.name
        Accessible.description: choices.Accessible.description
        onActivated: index => {
            choices.activated(index)
            currentIndex = Qt.binding(() => choices.currentIndex)
        }
    }
    Flow {
        id: tiles
        anchors.fill: parent
        visible: choices.tiled
        spacing: choices.gap
        Repeater {
            id: tileRepeater
            model: choices.count <= 8 ? choices.model : []
            delegate: Button {
                id: tile
                required property int index
                required property var modelData
                objectName: choices.objectName + "Option-" + index
                width: Math.ceil(tileLabel.implicitWidth) + 2 * choices.tilePadding
                height: Theme.controlHeight
                padding: 0
                hoverEnabled: true
                checked: index === choices.currentIndex
                Accessible.role: Accessible.RadioButton
                Accessible.checkable: true
                Accessible.checked: checked
                Accessible.name: choices.label(modelData)
                onClicked: choices.activated(index)
                contentItem: UiText {
                    id: tileLabel
                    text: choices.label(tile.modelData)
                    textFormat: Text.PlainText
                    font.weight: Font.DemiBold
                    horizontalAlignment: Text.AlignHCenter
                    verticalAlignment: Text.AlignVCenter
                    color: tile.checked ? Theme.text : Theme.secondary
                }
                background: Rectangle {
                    radius: 8
                    color: tile.checked ? Theme.selected : tile.down ? Theme.pressed : tile.hovered ? Theme.hover : Theme.background
                    border.color: tile.checked || tile.activeFocus ? Theme.accent : Theme.border
                }
            }
        }
    }
}
