package it.pinnella.spicci.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import it.pinnella.spicci.R

/**
 * Icons a category can have. [key] is what the database stores: never rename a key.
 * New icons go at the end, so the grid in New category keeps its order.
 */
enum class CategoryIcon(val key: String, @param:DrawableRes val drawable: Int, @param:StringRes val label: Int) {
    Cart("cart", R.drawable.ic_cat_cart, R.string.icon_cart),
    Restaurant("restaurant", R.drawable.ic_cat_restaurant, R.string.icon_restaurant),
    Coffee("coffee", R.drawable.ic_cat_coffee, R.string.icon_coffee),
    Home("home", R.drawable.ic_cat_home, R.string.icon_home),
    Bolt("bolt", R.drawable.ic_cat_bolt, R.string.icon_bolt),
    Car("car", R.drawable.ic_cat_car, R.string.icon_car),
    Fuel("fuel", R.drawable.ic_cat_fuel, R.string.icon_fuel),
    Bus("bus", R.drawable.ic_cat_bus, R.string.icon_bus),
    Flight("flight", R.drawable.ic_cat_flight, R.string.icon_flight),
    Heart("heart", R.drawable.ic_cat_heart, R.string.icon_heart),
    Medication("medication", R.drawable.ic_cat_medication, R.string.icon_medication),
    Fitness("fitness", R.drawable.ic_cat_fitness, R.string.icon_fitness),
    Star("star", R.drawable.ic_cat_star, R.string.icon_star),
    Movie("movie", R.drawable.ic_cat_movie, R.string.icon_movie),
    Book("book", R.drawable.ic_cat_book, R.string.icon_book),
    School("school", R.drawable.ic_cat_school, R.string.icon_school),
    Child("child", R.drawable.ic_cat_child, R.string.icon_child),
    Pets("pets", R.drawable.ic_cat_pets, R.string.icon_pets),
    Clothes("clothes", R.drawable.ic_cat_clothes, R.string.icon_clothes),
    Bag("bag", R.drawable.ic_cat_bag, R.string.icon_bag),
    Gift("gift", R.drawable.ic_cat_gift, R.string.icon_gift),
    Phone("phone", R.drawable.ic_cat_phone, R.string.icon_phone),
    Tag("tag", R.drawable.ic_cat_tag, R.string.icon_tag),
    Card("card", R.drawable.ic_cat_card, R.string.icon_card),
    Wallet("wallet", R.drawable.ic_cat_wallet, R.string.icon_wallet),
    ;

    companion object {
        val Default = Cart

        /** Drawable for a stored key; an unknown key (for example from a backup) gets a generic icon. */
        @DrawableRes
        fun drawableFor(key: String): Int = entries.find { it.key == key }?.drawable ?: R.drawable.ic_cat_generic
    }
}
