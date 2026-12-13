package cz.tenerife.guide.core.model.transport

enum class TagCategory {
    SERVICE_TYPE,
    ACCESSIBILITY,
    TARIFF_ZONE,
    OPERATOR_NOTE,
    CUSTOM
}

data class DepartureTag(
    val id: String,
    val label: String,
    val category: TagCategory = TagCategory.CUSTOM
)
