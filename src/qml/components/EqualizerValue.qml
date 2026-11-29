import QtQuick
import QtQuick.Controls
import "../theme"

SpinBox {
    id:valueControl
    property real amount:0
    property bool readOnly: false
    property int scaleFactor:1
    property string unit:""
    signal edited(real amount)
    implicitWidth:Math.round(124*Theme.fontScale);implicitHeight:Theme.controlHeight;editable:!readOnly
    leftPadding:24;rightPadding:24
    font.family:Theme.fontFamily;font.pixelSize:Math.max(12,Math.round(14*Theme.fontScale));font.weight:Font.Medium
    value:Math.round(amount*scaleFactor);stepSize:1
    validator:RegularExpressionValidator{regularExpression:/^-?\d*([.]\d*)?\s*(Hz|dB)?$/}
    textFromValue:(value,locale)=>(value/scaleFactor).toFixed(scaleFactor===1?0:scaleFactor===10?1:2)+unit
    valueFromText:(text,locale)=>Math.round(Number(text.replace(unit,"").trim())*scaleFactor)
    onValueModified:edited(value/scaleFactor)
    contentItem:TextInput{text:valueControl.textFromValue(valueControl.value,valueControl.locale);font:valueControl.font;color:valueControl.enabled||valueControl.readOnly?Theme.text:Theme.disabled;horizontalAlignment:Text.AlignHCenter;verticalAlignment:Text.AlignVCenter;readOnly:!valueControl.editable;validator:valueControl.validator;selectByMouse:true}
    background:Rectangle{radius:8;color:Theme.background;border.color:valueControl.activeFocus?Theme.accent:Theme.border}
    up.indicator:Rectangle {
        x:valueControl.width-width;width:22;height:valueControl.height;radius:7
        color:valueControl.up.pressed?Theme.pressed:valueControl.up.hovered?Theme.hover:"transparent"
        UiText{anchors.centerIn:parent;text:"+";basePixelSize:18;color:valueControl.enabled?Theme.secondary:Theme.disabled}
    }
    down.indicator:Rectangle {
        width:22;height:valueControl.height;radius:7
        color:valueControl.down.pressed?Theme.pressed:valueControl.down.hovered?Theme.hover:"transparent"
        UiText{anchors.centerIn:parent;text:"−";basePixelSize:18;color:valueControl.enabled?Theme.secondary:Theme.disabled}
    }
}
