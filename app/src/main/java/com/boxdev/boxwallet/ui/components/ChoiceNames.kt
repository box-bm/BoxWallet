package com.boxdev.boxwallet.ui.components

import androidx.annotation.StringRes
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.AccountColor

/**
 * What a screen reader says for each icon in the pickers: what the drawing shows, in the user's language. An icon
 * added to the options needs its name here; `ChoiceNamesTest` checks it.
 */
internal val iconNames: Map<String, Int> = mapOf(
    "Category" to R.string.icon_category,
    "ShoppingCart" to R.string.icon_shopping_cart,
    "Restaurant" to R.string.icon_restaurant,
    "DirectionsCar" to R.string.icon_directions_car,
    "Home" to R.string.icon_home,
    "LocalHospital" to R.string.icon_local_hospital,
    "School" to R.string.icon_school,
    "Work" to R.string.icon_work,
    "SportsEsports" to R.string.icon_sports_esports,
    "Flight" to R.string.icon_flight,
    "Savings" to R.string.icon_savings,
    "AccountBalance" to R.string.icon_account_balance,
    "Payments" to R.string.icon_payments,
    "LocalGroceryStore" to R.string.icon_local_grocery_store,
    "Checkroom" to R.string.icon_checkroom,
    "Wifi" to R.string.icon_wifi,
    "Bolt" to R.string.icon_bolt,
    "Pets" to R.string.icon_pets,
    "FitnessCenter" to R.string.icon_fitness_center,
    "Movie" to R.string.icon_movie,
    "MusicNote" to R.string.icon_music_note,
    "Videocam" to R.string.icon_videocam,
    "Headphones" to R.string.icon_headphones,
    "SportsBasketball" to R.string.icon_sports_basketball,
    "TheaterComedy" to R.string.icon_theater_comedy,
    "Casino" to R.string.icon_casino,
    "LocalCafe" to R.string.icon_local_cafe,
    "LocalBar" to R.string.icon_local_bar,
    "Cake" to R.string.icon_cake,
    "LocalPizza" to R.string.icon_local_pizza,
    "Fastfood" to R.string.icon_fastfood,
    "DirectionsBus" to R.string.icon_directions_bus,
    "Train" to R.string.icon_train,
    "DirectionsBike" to R.string.icon_directions_bike,
    "LocalTaxi" to R.string.icon_local_taxi,
    "LocalGasStation" to R.string.icon_local_gas_station,
    "TwoWheeler" to R.string.icon_two_wheeler,
    "LocalMall" to R.string.icon_local_mall,
    "LocalFlorist" to R.string.icon_local_florist,
    "Watch" to R.string.icon_watch,
    "Diamond" to R.string.icon_diamond,
    "ShoppingBag" to R.string.icon_shopping_bag,
    "Spa" to R.string.icon_spa,
    "SelfImprovement" to R.string.icon_self_improvement,
    "MonitorHeart" to R.string.icon_monitor_heart,
    "MedicalServices" to R.string.icon_medical_services,
    "Smartphone" to R.string.icon_smartphone,
    "Computer" to R.string.icon_computer,
    "Tv" to R.string.icon_tv,
    "PhoneAndroid" to R.string.icon_phone_android,
    "Devices" to R.string.icon_devices,
    "Cloud" to R.string.icon_cloud,
    "WaterDrop" to R.string.icon_water_drop,
    "LocalLaundryService" to R.string.icon_local_laundry_service,
    "Whatshot" to R.string.icon_whatshot,
    "AcUnit" to R.string.icon_ac_unit,
    "CreditCard" to R.string.icon_credit_card,
    "AttachMoney" to R.string.icon_attach_money,
    "TrendingUp" to R.string.icon_trending_up,
    "AccountBalanceWallet" to R.string.icon_account_balance_wallet,
    "MonetizationOn" to R.string.icon_monetization_on,
    "MenuBook" to R.string.icon_menu_book,
    "AutoStories" to R.string.icon_auto_stories,
    "Backpack" to R.string.icon_backpack,
    "CardGiftcard" to R.string.icon_card_giftcard,
    "ChildCare" to R.string.icon_child_care,
    "Elderly" to R.string.icon_elderly,
    "Apartment" to R.string.icon_apartment,
    "Cottage" to R.string.icon_cottage,
    "Park" to R.string.icon_park,
    "Celebration" to R.string.icon_celebration,
    "Redeem" to R.string.icon_redeem,
    "Notifications" to R.string.icon_notifications,
    "Star" to R.string.icon_star,
    "Wallet" to R.string.icon_wallet,
    "LocalAtm" to R.string.icon_local_atm,
    "Euro" to R.string.icon_euro,
    "CurrencyExchange" to R.string.icon_currency_exchange,
    "Store" to R.string.icon_store,
)

/** The name of the icon saved as [key]; an unknown key shows the fallback icon, so it takes its name. */
@StringRes
fun iconName(key: String): Int = iconNames[key] ?: R.string.icon_category

@get:StringRes
val AccountColor.nameRes: Int
    get() = when (this) {
        AccountColor.DEFAULT -> R.string.color_default
        AccountColor.RED -> R.string.color_red
        AccountColor.ORANGE -> R.string.color_orange
        AccountColor.AMBER -> R.string.color_amber
        AccountColor.LIME -> R.string.color_lime
        AccountColor.GREEN -> R.string.color_green
        AccountColor.TEAL -> R.string.color_teal
        AccountColor.CYAN -> R.string.color_cyan
        AccountColor.BLUE -> R.string.color_blue
        AccountColor.INDIGO -> R.string.color_indigo
        AccountColor.PURPLE -> R.string.color_purple
        AccountColor.PINK -> R.string.color_pink
    }
