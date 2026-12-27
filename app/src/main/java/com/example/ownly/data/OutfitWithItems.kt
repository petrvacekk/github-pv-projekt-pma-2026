package com.example.ownly.data

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class OutfitWithItems(
    @Embedded val outfit: Outfit,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = OutfitItemCrossRef::class,
            parentColumn = "outfitId",
            entityColumn = "clothingItemId"
        )
    )
    val items: List<ClothingItem>
)
