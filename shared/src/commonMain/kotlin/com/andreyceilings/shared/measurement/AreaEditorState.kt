package com.andreyceilings.shared.measurement

import kotlinx.serialization.Serializable

@Serializable
enum class AreaTool { RECTANGLE, POLYGON, CIRCLE }

@Serializable
data class AreaPropertiesInput(val uuid: String, val note: String, val role: AreaRole, val diameter: String,
    val diameterMeasured: Boolean=false, val initialNote: String=note, val initialRole: AreaRole=role, val initialDiameter: String=diameter,
    val width: String? = null, val height: String? = null, val initialWidth: String? = width, val initialHeight: String? = height
) {
    val dirty get()=note!=initialNote || role!=initialRole || diameter!=initialDiameter || diameterMeasured ||
        width != initialWidth || height != initialHeight
}

@Serializable
data class AreaEditorState(
    val edits: Map<String,AreaFeatureEdit> = emptyMap(), val quantities: Map<String,Long> = emptyMap(),
    val selected: String? = null, val tool: AreaTool? = null, val role: AreaRole = AreaRole.OBSTACLE,
    val element: String? = null, val vertices: List<PointPositionMm> = emptyList(),
    val diameter: String = "", val moveVertex: Int? = null, val drag: AreaFeature? = null,
    val mountingIndex: Int? = null, val properties: AreaPropertiesInput? = null,
    val dismissProperties: Boolean = false, val deleteConfirm: Boolean = false, val quantityConfirm: String? = null
) {
    val dirty get()=edits.isNotEmpty() || quantities.isNotEmpty() ||
        (tool!=null && (vertices.isNotEmpty() || diameter.isNotBlank())) || properties?.dirty==true
    fun history()=copy(tool=null,vertices=emptyList(),drag=null,mountingIndex=null,properties=null,
        dismissProperties=false,deleteConfirm=false,quantityConfirm=null)
}

internal fun encodeAreaElementSnapshots(elements: List<MeasurementElement>): kotlinx.serialization.json.JsonElement =
    mountingCodec.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(MeasurementElement.serializer()),elements)
internal fun decodeAreaElementSnapshots(value: kotlinx.serialization.json.JsonElement?): List<MeasurementElement> =
    value?.let {mountingCodec.decodeFromJsonElement(kotlinx.serialization.builtins.ListSerializer(MeasurementElement.serializer()),it)} ?: emptyList()
