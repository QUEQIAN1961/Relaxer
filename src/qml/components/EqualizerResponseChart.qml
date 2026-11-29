import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import "../theme"

Rectangle {
    id: chart
    property string controlPrefix: "peq"
    required property var bands
    required property var response
    property int selectedBand: 0
    property bool editable: true
    readonly property var bandColors: ["#ef667c","#e99b51","#c0ae48","#64b98b","#4eb6c2","#668ed7","#a17ad4","#cb79b0"]
    signal bandRequested(int index)
    signal pointMoved(int index, real frequency, real gain)
    objectName: controlPrefix + "ResponseChart"
    onResponseChanged: {
        curve.requestPaint()
        responseLine.requestPaint()
    }
    Layout.fillWidth: true
    Layout.minimumWidth: 0
    implicitHeight: Math.min(286, Math.max(204, width * 0.44))
    radius: 10
    color: Theme.background
    border.color: Theme.border

    readonly property int tickFontSize: Math.round(11 * Theme.fontScale)
    readonly property real plotLeft: Math.max(36, tickFontSize * 3)
    readonly property real plotRight: Math.max(22, tickFontSize * 1.8)
    readonly property real plotTop: 16
    readonly property real plotBottom: Math.max(26, tickFontSize + 12)
    readonly property real plotWidth: Math.max(1, width - plotLeft - plotRight)
    readonly property real plotHeight: Math.max(1, height - plotTop - plotBottom)
    function freqX(f) { return plotLeft + Math.log(f / 20) / Math.log(1000) * plotWidth }
    function gainY(g) { return plotTop + (24 - g) / 48 * plotHeight }
    function pointFrequency(x) { return Math.max(20, Math.min(20000, 20 * Math.pow(1000, (x - plotLeft) / plotWidth))) }
    function pointGain(y) { return Math.max(-18, Math.min(18, 24 - (y - plotTop) / plotHeight * 48)) }

    Canvas {
        id: curve
        anchors.fill: parent
        onWidthChanged: requestPaint()
        onHeightChanged: requestPaint()
        Connections { target: settingsBridge; function onSettingsChanged() { curve.requestPaint() } }

        onPaint: {
            const ctx = getContext("2d")
            ctx.clearRect(0, 0, width, height)
            ctx.font = chart.tickFontSize + "px sans-serif"
            ctx.lineWidth = 1
            ctx.fillStyle = Theme.secondary
            ctx.strokeStyle = Theme.border

            const ticks = [20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000]
            const labels = chart.plotWidth >= chart.tickFontSize * 34 ? ticks : [20, 100, 1000, 5000, 20000]
            ctx.textAlign = "center"
            for (const frequency of ticks) {
                const x = chart.freqX(frequency)
                ctx.beginPath()
                ctx.moveTo(x, chart.plotTop)
                ctx.lineTo(x, height - chart.plotBottom)
                ctx.stroke()
                if (labels.includes(frequency))
                    ctx.fillText(frequency >= 1000 ? (frequency / 1000) + "k" : String(frequency), x, height - 8)
            }
            ctx.textAlign = "right"
            for (const gain of [-24, -12, 0, 12, 24]) {
                const y = chart.gainY(gain)
                ctx.beginPath()
                ctx.moveTo(chart.plotLeft, y)
                ctx.lineTo(width - chart.plotRight, y)
                ctx.stroke()
                ctx.fillText((gain > 0 ? "+" : "") + gain, chart.plotLeft - 7, y + 4)
            }

            ctx.save()
            ctx.beginPath()
            ctx.rect(chart.plotLeft, chart.plotTop, chart.plotWidth, chart.plotHeight)
            ctx.clip()
            const ink = Theme.accent
            const fill = ctx.createLinearGradient(0, chart.plotTop, 0, height - chart.plotBottom)
            fill.addColorStop(0, Qt.rgba(ink.r, ink.g, ink.b, 0.16))
            fill.addColorStop(1, Qt.rgba(ink.r, ink.g, ink.b, 0.035))
            ctx.fillStyle = fill
            ctx.beginPath()
            ctx.moveTo(chart.freqX(20), chart.gainY(0))
            for (const point of chart.response)
                ctx.lineTo(chart.freqX(point.frequency), chart.gainY(point.gain))
            ctx.lineTo(chart.freqX(20000), chart.gainY(0))
            ctx.closePath()
            ctx.fill()
            ctx.restore()
        }
    }
    Rectangle {
        objectName: chart.controlPrefix + "ZeroDbBaseline"
        x: chart.plotLeft
        y: Math.round(chart.gainY(0))
        width: chart.plotWidth
        height: 1
        color: Theme.dark ? "#96969f" : "#b9b9c2"
    }
    Canvas {
        id: responseLine
        objectName: chart.controlPrefix + "FilterResponseLine"
        anchors.fill: parent
        onWidthChanged: requestPaint()
        onHeightChanged: requestPaint()
        Connections { target: settingsBridge; function onSettingsChanged() { responseLine.requestPaint() } }
        onPaint: {
            const ctx = getContext("2d")
            ctx.clearRect(0, 0, width, height)
            ctx.save()
            ctx.beginPath()
            ctx.rect(chart.plotLeft, chart.plotTop, chart.plotWidth, chart.plotHeight)
            ctx.clip()
            ctx.strokeStyle = Theme.accent
            ctx.lineWidth = 2.2
            ctx.beginPath()
            const response = chart.response
            for (let i = 0; i < response.length; ++i) {
                const point = response[i]
                const x = chart.freqX(point.frequency)
                const y = chart.gainY(point.gain)
                if (i === 0)
                    ctx.moveTo(x, y)
                else
                    ctx.lineTo(x, y)
            }
            ctx.stroke()
            ctx.restore()
        }
    }
    Repeater {
        model: chart.bands
        delegate: Rectangle {
            id: handle
            required property int index
            required property var modelData
            readonly property bool selected: chart.selectedBand === index
            objectName: chart.controlPrefix + "BandHandle-" + index
            width: selected ? 22 : 17
            height: width
            radius: width / 2
            x: chart.freqX(modelData.frequency) - width / 2
            y: chart.gainY(modelData.type < 3 ? modelData.gain : 0) - height / 2
            z: selected ? 1 : 0
            color: modelData.enabled ? chart.bandColors[index] : Theme.background
            border.width: selected ? 2 : 1
            border.color: modelData.enabled ? Theme.background : chart.bandColors[index]
            UiText {
                anchors.centerIn: parent
                text: handle.index + 1
                basePixelSize: 10
                color: handle.modelData.enabled ? "#18191c" : Theme.secondary
            }
        }
    }
    MouseArea {
        id: chartDrag
        objectName: chart.controlPrefix + "CurveDrag"
        anchors.fill: parent
        z: 2
        preventStealing: true
        property int dragBand: -1
        property int hoveredBand: -1
        hoverEnabled: true
        cursorShape: hoveredBand >= 0 ? (chart.editable ? Qt.SizeAllCursor : Qt.PointingHandCursor) : Qt.ArrowCursor
        function bandAt(x, y) {
            let closest = 28
            let found = -1
            for (let i = 0; i < chart.bands.length; ++i) {
                const band = chart.bands[i]
                const dx = chart.freqX(band.frequency) - x
                const dy = chart.gainY(band.type < 3 ? band.gain : 0) - y
                const distance = Math.sqrt(dx * dx + dy * dy)
                if (distance < closest || (distance === closest && i === chart.selectedBand)) {
                    closest = distance
                    found = i
                }
            }
            return found
        }
        onPressed: mouse => {
            dragBand = bandAt(mouse.x, mouse.y)
            if (dragBand < 0)
                mouse.accepted = false
            else
                chart.bandRequested(dragBand)
        }
        onPositionChanged: mouse => {
            hoveredBand = bandAt(mouse.x, mouse.y)
            if (chart.editable && pressed && dragBand >= 0)
                chart.pointMoved(dragBand, chart.pointFrequency(mouse.x), chart.pointGain(mouse.y))
        }
        onReleased: dragBand = -1
        onCanceled: dragBand = -1
        onExited: hoveredBand = -1
        HintBubble {
            objectName: chart.controlPrefix + "NodeDragHint"
            visible: chart.editable && chartDrag.hoveredBand >= 0 && !chartDrag.pressed
            text: visible && chart.bands[chartDrag.hoveredBand].type < 3
                ? "拖动调整频率与增益" : "左右拖动调整频率"
        }
    }
}
