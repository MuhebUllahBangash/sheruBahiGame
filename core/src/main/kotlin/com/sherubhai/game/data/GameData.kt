package com.sherubhai.game.data

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3

enum class GraphicsQuality(
    val label: String,
    val drawDistance: Float,
    val maxPeds: Int,
    val maxTraffic: Int,
    val detailedShadows: Boolean
) {
    LOW("LOW", 95f, 6, 4, false),
    MEDIUM("MEDIUM", 145f, 12, 7, false),
    HIGH("HIGH", 210f, 18, 10, true)
}

enum class OutfitType(
    val id: String,
    val displayName: String,
    val price: Int,
    val jacketColor: Color,
    val trimColor: Color,
    val trouserColor: Color
) {
    FLAME_JACKET(
        "flame",
        "Blue Flame Jacket",
        0,
        Color(0.08f, 0.36f, 0.90f, 1f),
        Color(0.95f, 0.97f, 1f, 1f),
        Color(0.93f, 0.94f, 0.97f, 1f)
    ),
    ROYAL_GOLD(
        "royal",
        "Royal Gold King",
        450,
        Color(0.85f, 0.66f, 0.14f, 1f),
        Color(0.18f, 0.14f, 0.08f, 1f),
        Color(0.16f, 0.16f, 0.20f, 1f)
    ),
    NEON_RIDER(
        "neon",
        "Neon Street Rider",
        850,
        Color(0.12f, 0.14f, 0.22f, 1f),
        Color(0.05f, 0.90f, 0.95f, 1f),
        Color(0.10f, 0.11f, 0.16f, 1f)
    )
}

enum class VehicleType(
    val id: String,
    val displayName: String,
    val price: Int,
    val maxSpeed: Float,
    val accel: Float,
    val handling: Float,
    val maxHealth: Float,
    val isBike: Boolean
) {
    CITY_SEDAN("sedan", "City Sedan", 0, 23f, 14f, 2.5f, 120f, false),
    MOTORCYCLE("bike", "Sheru Superbike", 350, 31f, 21f, 3.4f, 85f, true),
    SPORTS_CAR("sports", "Lion GT Sports", 800, 38f, 24f, 2.9f, 140f, false),
    POLICE_CAR("police", "Interceptor Cruiser", 1200, 34f, 21f, 2.7f, 170f, false)
}

enum class WeaponType(
    val id: String,
    val displayName: String,
    val price: Int,
    val ammoPrice: Int,
    val damage: Float,
    val fireRate: Float,
    val range: Float,
    val isRanged: Boolean,
    val ammoPackSize: Int
) {
    FISTS("fists", "Lion Fists", 0, 0, 24f, 0.36f, 2.8f, false, 0),
    BAT("bat", "Golden Bat", 200, 0, 40f, 0.48f, 3.3f, false, 0),
    PISTOL("pistol", "Blaster Pistol", 400, 75, 36f, 0.30f, 40f, true, 24),
    RIFLE("rifle", "Turbo Pulse Rifle", 900, 130, 28f, 0.13f, 50f, true, 45)
}

enum class PlayerAnimState {
    IDLE, WALK, RUN, JUMP, PUNCH, FIGHT_KICK, WEAPON_HOLD, DRIVING
}

data class AABB(
    val minX: Float,
    val minZ: Float,
    val maxX: Float,
    val maxZ: Float,
    val height: Float
)

data class Landmark(
    val name: String,
    val x: Float,
    val z: Float,
    val radius: Float
)

enum class MissionType {
    EXPLORE,
    VISIT_GARAGE,
    COLLECT_PACKAGE,
    DELIVER_ITEM,
    STREET_RACE,
    ESCAPE_POLICE,
    DEFEAT_GANG,
    RESCUE_FRIEND,
    VEHICLE_CHALLENGE,
    FINAL_BOSS
}

data class MissionDef(
    val id: Int,
    val title: String,
    val instructions: String,
    val type: MissionType,
    val reward: Int,
    val timeLimit: Float,
    val targetX: Float,
    val targetZ: Float
)

class DamageIndicator {
    var active = false
    var text = ""
    val worldPos = Vector3()
    var timer = 0f
    val color = Color(Color.YELLOW)
}