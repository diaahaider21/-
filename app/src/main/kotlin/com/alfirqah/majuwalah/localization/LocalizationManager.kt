package com.alfirqah.majuwalah.localization

/**
 * Central bilingual catalog (Arabic RTL default + English LTR).
 * Returns shaped visual strings for LibGDX BitmapFont labels when Arabic is active.
 */
object LocalizationManager {

    var currentLanguage: Language = Language.AR
        private set

    fun setLanguage(language: Language) {
        currentLanguage = language
    }

    fun isRtl(): Boolean = currentLanguage.isRtl

    fun raw(key: String): String {
        val entry = strings[key] ?: return key
        return if (currentLanguage == Language.AR) entry.first else entry.second
    }

    fun t(key: String): String {
        val text = raw(key)
        return if (currentLanguage == Language.AR) ArabicTextShaper.shapeAndReorder(text) else text
    }

    fun format(key: String, vararg args: Any): String {
        val pattern = raw(key)
        val formatted = try {
            String.format(pattern, *args)
        } catch (_: Exception) {
            pattern
        }
        return if (currentLanguage == Language.AR) ArabicTextShaper.shapeAndReorder(formatted) else formatted
    }

    fun shapeDynamic(text: String): String {
        return if (currentLanguage == Language.AR) ArabicTextShaper.shapeAndReorder(text) else text
    }

    private val strings: Map<String, Pair<String, String>> = mapOf(
        "app_title" to ("الفرقة المجوقلة" to "AL-FIRQAH AL-MUJAWWALAH"),
        "app_subtitle" to ("لعبة استراتيجية عسكرية ثلاثية الأبعاد" to "3D Real-Time Tactical Strategy"),
        "menu_campaign" to ("الحملة العسكرية (6 مهام)" to "Campaign (6 Missions)"),
        "menu_skirmish" to ("مناوشة حرة (8 خرائط)" to "Skirmish (8 Maps)"),
        "menu_training" to ("التدريب الميداني" to "Training Mode"),
        "menu_difficulty" to ("مستوى الذكاء الاصطناعي" to "AI Difficulty"),
        "ai_easy" to ("سهل" to "Easy"),
        "ai_normal" to ("متوسط" to "Normal"),
        "ai_hard" to ("صعب" to "Hard"),
        "menu_settings" to ("الإعدادات" to "Settings"),
        "menu_language_toggle" to ("اللغة: العربية (تبديل إلى EN)" to "Language: English (Switch to AR)"),
        "menu_load_saved" to ("استئناف المعركة المحفوظة" to "Load Saved Match"),
        "menu_phase_badge" to ("3 فصائل • 8 خرائط • حملة ومناوشة وتدريب • حفظ وصوت" to "3 Factions • 8 Maps • Campaign, Skirmish & Training • Save & Audio"),
        "skirmish_player_faction" to ("فصيلك" to "Your Faction"),
        "skirmish_enemy_faction" to ("فصيل العدو" to "Opponent Faction"),
        "skirmish_map" to ("ساحة المعركة" to "Battlefield Map"),
        "skirmish_funds" to ("التمويل الأولي" to "Starting Funds"),
        "skirmish_launch" to ("بدء المعركة" to "Launch Battle"),
        "camp_launch" to ("بدء المهمة" to "Start Mission"),
        "camp_m1_title" to ("عاصفة الصحراء" to "Operation Sandstorm"),
        "camp_m1_brief" to ("تأمين طريق الإمداد المركزي وطرد طلائع قوات التنين من قطاع الصحراء." to "Secure the Central Supply Highway and clear Dragon Forces from Desert Conflict."),
        "camp_m2_title" to ("درع الميناء" to "Harbor Shield"),
        "camp_m2_brief" to ("استعادة الميناء الساحلي وحماية الجسور من كمائن المقاومة السريعة." to "Reclaim Coastal Port and defend the causeways against rapid Resistance ambushes."),
        "camp_m3_title" to ("الوادي الحديدي" to "Iron Canyon"),
        "camp_m3_brief" to ("قيادة هجوم قوات التنين عبر الممر الجبلي لكسر تحصينات القوات النظامية." to "Lead Dragon Forces through Mountain Pass to break Regular armor fortifications."),
        "camp_m4_title" to ("الجسران التوأم" to "Twin Bridges"),
        "camp_m4_brief" to ("استخدام كمائن المقاومة والدفاع المضاد للدروع للسيطرة على معابر النهر." to "Use Resistance ambush squads and anti-armor rockets to control River Crossing."),
        "camp_m5_title" to ("الذهب الأسود" to "Black Gold"),
        "camp_m5_brief" to ("السيطرة على حقول النفط في مصفاة النفط وهزيمة فرقة مدرعة كاملة." to "Capture the central oil fields at Oil Refinery and defeat an armored regiment."),
        "camp_m6_title" to ("ضربة القمة" to "Summit Strike"),
        "camp_m6_brief" to ("المواجهة الحاسمة على الحدود المتجمدة مع تفوق جوي ومدفعي شامل." to "Final decisive clash at Frozen Frontier featuring combined armor and air support."),
        "train_step_1" to ("تدريب (1/5): انقر على وحدة أو اسحب لاختيار مجموعة" to "TRAINING (1/5): Tap a unit or drag a selection box"),
        "train_step_2" to ("تدريب (2/5): انقر على الطريق لإصدار أمر تحرك" to "TRAINING (2/5): Tap terrain to issue a Move order"),
        "train_step_3" to ("تدريب (3/5): اختر مركز القيادة وشيد منشأة جديدة" to "TRAINING (3/5): Select Command Center and place a building"),
        "train_step_4" to ("تدريب (4/5): اختر الثكنة أو المصنع ودرب وحدة جديدة" to "TRAINING (4/5): Select Barracks or War Factory and train a unit"),
        "train_step_5" to ("تدريب (5/5): تقدم لتدمير أهداف التدريب المعادية" to "TRAINING (5/5): Advance and eliminate the training target squad"),
        "train_step_done" to ("اكتمل التدريب الميداني بنجاح!" to "Field Training Complete!"),
        "hud_money" to ("المال" to "Money"),
        "hud_energy" to ("الطاقة" to "Energy"),
        "hud_supply" to ("الإمداد" to "Supply"),
        "hud_map_desert" to ("صراع الصحراء" to "Desert Conflict"),
        "hud_pause" to ("إيقاف" to "Pause"),
        "hud_resume" to ("استئناف" to "Resume"),
        "hud_save_match" to ("حفظ المعركة" to "Save Match"),
        "hud_back_menu" to ("القائمة الرئيسية" to "Main Menu"),
        "hud_settings" to ("الإعدادات" to "Settings"),
        "hud_move" to ("تحرك" to "Move"),
        "hud_stop" to ("توقف" to "Stop"),
        "hud_attack" to ("هجوم" to "Attack"),
        "hud_attack_move" to ("هجوم أثناء التقدم" to "Attack-Move"),
        "hud_patrol" to ("دورية" to "Patrol"),
        "hud_pan_mode" to ("وضع السحب: كاميرا" to "Drag: Pan Cam"),
        "hud_select_mode" to ("وضع السحب: تحديد" to "Drag: Select"),
        "hud_zoom_in" to ("+" to "+"),
        "hud_zoom_out" to ("-" to "-"),
        "hud_longpress_title" to ("خيارات تكتيكية" to "Tactical Orders"),
        "hud_focus_cam" to ("تركيز الكاميرا" to "Focus Cam"),
        "hud_cancel" to ("إلغاء" to "Cancel"),
        "hud_select_hint" to ("انقر لتحديد وحدة أو اسحب لاختيار مجموعة • انقر عدواً للهجوم • اضغط مطولاً للخيارات" to "Tap to select or drag box • Tap enemy to attack • Long-press for options"),
        "hud_camera_hint" to ("اسحب بإصبعين أو زر الماوس الأيمن للتحريك • قرّب باللمس أو العجلة" to "Two-finger drag / RMB pan • Pinch / Wheel zoom"),
        "hud_selected_none" to ("لا يوجد تحديد" to "No Selection"),
        "hud_selected_count" to ("الوحدات المحددة: %d" to "Selected Units: %d"),
        "hud_hp" to ("الصحة" to "HP"),
        "hud_armor" to ("الدرع" to "Armor"),
        "hud_speed" to ("السرعة" to "Speed"),
        "hud_faction_regular" to ("القوات النظامية" to "Regular Forces"),
        "hud_faction_dragon" to ("قوات التنين" to "Dragon Forces"),
        "hud_faction_resistance" to ("قوات المقاومة" to "Resistance Forces"),
        "faction_desc_regular" to ("توازن ناري، دبابات ثقيلة، مدفعية، دفاع جوي وتحصينات قوية" to "Balanced firepower, heavy tanks, artillery, anti-air & fortifications"),
        "faction_desc_dragon" to ("وحدات هجومية سريعة، راجمات صواريخ ومروحيات ضاربة" to "Fast shock armor, rocket artillery, and rapid strike helicopters"),
        "faction_desc_resistance" to ("كمائن سريعة، قناصة، مضادات دروع وطائرات مسيرة خفيفة" to "Agile ambush squads, snipers, RPG teams, technicals & tactical drones"),
        "unit_mbt" to ("دبابة قتال رئيسية" to "Main Battle Tank"),
        "unit_heavy_tank" to ("دبابة ثقيلة" to "Heavy Fortress Tank"),
        "unit_artillery" to ("مدفعية ذاتية" to "Self-Propelled Artillery"),
        "unit_aa_vehicle" to ("مدرعة دفاع جوي" to "Quad Anti-Air Tank"),
        "unit_recon" to ("مركبة استطلاع" to "Recon Vehicle"),
        "unit_rifleman" to ("جندي مشاة" to "Rifleman Squad"),
        "unit_heavy_infantry" to ("مشاة ثقيلة" to "Heavy Infantry"),
        "unit_anti_tank" to ("جندي مضاد للدروع" to "Anti-Tank Trooper"),
        "unit_anti_air" to ("دفاع جوي محمول" to "SAM Infantry"),
        "unit_regular_heli" to ("مروحية هجومية" to "Attack Helicopter"),
        "unit_dragon_mbt" to ("دبابة التنين" to "Dragon Battle Tank"),
        "unit_dragon_rifleman" to ("مشاة التنين" to "Dragon Rifleman"),
        "unit_dragon_grenadier" to ("قاذف قنابل" to "Dragon Grenadier"),
        "unit_dragon_anti_tank" to ("صائد الدروع" to "Dragon Anti-Tank"),
        "unit_dragon_anti_air" to ("صائد جوي" to "Dragon SAM Trooper"),
        "unit_dragon_scout" to ("عربة استطلاع سريعة" to "Dragon Fast IFV"),
        "unit_dragon_rocket_artillery" to ("راجمة صواريخ" to "Dragon Rocket Artillery"),
        "unit_dragon_aa_vehicle" to ("مضاد جوي سريع" to "Dragon Flak Halftrack"),
        "unit_dragon_heli" to ("مروحية التنين" to "Dragon Strike Gunship"),
        "unit_resistance_fighter" to ("مقاتل مقاومة" to "Resistance Fighter"),
        "unit_resistance_rpg" to ("رامي آر بي جي" to "Ambush RPG Team"),
        "unit_resistance_sniper" to ("قناص تكتيكي" to "Tactical Sniper"),
        "unit_resistance_stinger" to ("رامي ستينغر" to "Stinger AA Trooper"),
        "unit_resistance_technical" to ("عربة مسلحة سريعة" to "Armed Technical"),
        "unit_resistance_apc" to ("ناقلة جند مدرعة" to "Ambush APC"),
        "unit_resistance_scorpion" to ("دبابة خفيفة سريعة" to "Scorpion Light Tank"),
        "unit_resistance_mortar" to ("شاحنة هاون" to "Mobile Mortar Truck"),
        "unit_resistance_drone" to ("مسيرة هجومية" to "Tactical Combat Drone"),
        "building_command_center" to ("مركز القيادة" to "Command Center"),
        "building_power_plant" to ("محطة الطاقة" to "Power Plant"),
        "building_barracks" to ("ثكنة المشاة" to "Barracks"),
        "building_war_factory" to ("مصنع المركبات" to "War Factory"),
        "building_airfield" to ("القاعدة الجوية" to "Airfield"),
        "building_supply_depot" to ("مستودع الإمداد" to "Supply Depot"),
        "building_radar_station" to ("محطة الرادار" to "Radar Station"),
        "building_repair_facility" to ("ورشة الإصلاح" to "Repair Facility"),
        "building_defense_tower" to ("برج دفاعي" to "Defense Tower"),
        "hud_build_base" to ("بناء" to "Build"),
        "hud_repair" to ("إصلاح ($100)" to "Repair ($100)"),
        "hud_cancel_queue" to ("إلغاء الأخير" to "Cancel Last"),
        "hud_cancel_place" to ("إلغاء البناء" to "Cancel Build"),
        "hud_low_power" to ("نقص طاقة!" to "LOW POWER!"),
        "hud_radar_online" to ("الرادار: متصل" to "RADAR: ONLINE"),
        "hud_radar_offline" to ("الرادار: غير متصل" to "RADAR: OFFLINE"),
        "hud_victory" to ("نصر عسكري!" to "VICTORY!"),
        "hud_victory_body" to ("تم القضاء على كافة قواعد ووحدات العدو بنجاح." to "All enemy bases and combat units eliminated."),
        "hud_defeat" to ("هزيمة" to "DEFEAT"),
        "hud_defeat_body" to ("تم تدمير قيادتك وقواتك الميدانية." to "Your base and field forces were destroyed."),
        "hud_play_again" to ("إعادة المعركة" to "Play Again"),
        "hud_constructing" to ("قيد الإنشاء: %d%%" to "Building: %d%%"),
        "hud_queue" to ("قائمة الإنتاج: %d/5 (%d%%)" to "Queue: %d/5 (%d%%)"),
        "hud_rally_hint" to ("انقر الأرض لتحديد نقطة التجمع" to "Tap ground to set Rally Point"),
        "hud_place_hint" to ("اسحب لمعاينة الموقع ثم انقر للتشييد" to "Move to preview & tap terrain to place"),
        "err_insufficient_resources" to ("الموارد غير كافية (المال أو الإمداد)!" to "Insufficient Money or Supply!"),
        "err_missing_prereq" to ("المتطلبات الإنشائية غير مكتملة!" to "Missing prerequisite structure!"),
        "err_blocked_terrain" to ("التضاريس غير مناسبة للبناء هنا" to "Terrain unsuitable for construction!"),
        "err_overlaps" to ("لا يمكن البناء فوق مبنى أو وحدة" to "Cannot build over buildings or units!"),
        "err_queue_full" to ("طابور الإنتاج ممتلئ (الحد 5)" to "Production queue full (max 5)!"),
        "msg_building_placed" to ("بدأ تشييد المنشأة" to "Construction started"),
        "msg_rally_updated" to ("تم تحديث نقطة التجمع" to "Rally point updated"),
        "msg_match_saved" to ("تم حفظ تقدم المعركة محلياً" to "Match progress saved locally"),
        "err_no_saved_match" to ("لا توجد معركة محفوظة" to "No saved match found"),
        "settings_title" to ("إعدادات اللعبة" to "Game Settings"),
        "settings_language" to ("لغة الواجهة" to "Interface Language"),
        "settings_graphics" to ("جودة الرسوميات" to "Graphics Quality"),
        "settings_quality_low" to ("منخفضة" to "Low"),
        "settings_quality_medium" to ("متوسطة" to "Medium"),
        "settings_quality_high" to ("عالية" to "High"),
        "settings_camera_speed" to ("سرعة الكاميرا" to "Camera Speed"),
        "settings_sound" to ("مستوى الصوت" to "Master Audio"),
        "settings_back" to ("حفظ وعودة" to "Save & Back"),
        "ok" to ("حسناً" to "OK")
    )
}
