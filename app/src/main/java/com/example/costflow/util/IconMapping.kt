package com.example.costflow.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * iOS 版用 SF Symbols，安卓侧按语义映射到 Material Icons。
 * 未收录的名字回退到 Category，保证任何分类都能显示图标。
 */
private val sfToMaterial: Map<String, ImageVector> = mapOf(
    "fork.knife" to Icons.Filled.Restaurant,
    "cup.and.saucer.fill" to Icons.Filled.LocalCafe,
    "bus.fill" to Icons.Filled.DirectionsBus,
    "car.fill" to Icons.Filled.DirectionsCar,
    "fuelpump.fill" to Icons.Filled.LocalGasStation,
    "bag.fill" to Icons.Filled.ShoppingBag,
    "cart.fill" to Icons.Filled.ShoppingCart,
    "house.fill" to Icons.Filled.Home,
    "bolt.fill" to Icons.Filled.Bolt,
    "drop.fill" to Icons.Filled.WaterDrop,
    "gamecontroller.fill" to Icons.Filled.SportsEsports,
    "film.fill" to Icons.Filled.Movie,
    "music.note" to Icons.Filled.MusicNote,
    "airplane" to Icons.Filled.Flight,
    "tram.fill" to Icons.Filled.DirectionsBus,
    "phone.fill" to Icons.Filled.Phone,
    "wifi" to Icons.Filled.Wifi,
    "cross.fill" to Icons.Filled.LocalHospital,
    "pills.fill" to Icons.Filled.Medication,
    "book.fill" to Icons.Filled.Book,
    "graduationcap.fill" to Icons.Filled.School,
    "heart.fill" to Icons.Filled.Favorite,
    "gift.fill" to Icons.Filled.CardGiftcard,
    "pawprint.fill" to Icons.Filled.Pets,
    "scissors" to Icons.Filled.ContentCut,
    "tshirt.fill" to Icons.Filled.Checkroom,
    "shoe.fill" to Icons.AutoMirrored.Filled.DirectionsRun,
    "figure.run" to Icons.AutoMirrored.Filled.DirectionsRun,
    "dumbbell.fill" to Icons.Filled.FitnessCenter,
    "camera.fill" to Icons.Filled.PhotoCamera,
    "dollarsign.circle.fill" to Icons.Filled.AttachMoney,
    "briefcase.fill" to Icons.Filled.Work,
    "chart.line.uptrend.xyaxis" to Icons.AutoMirrored.Filled.ShowChart,
    "banknote.fill" to Icons.Filled.Payments,
    "creditcard.fill" to Icons.Filled.CreditCard,
    "building.columns.fill" to Icons.Filled.AccountBalance,
    "message.fill" to Icons.AutoMirrored.Filled.Chat,
    "hands.clap.fill" to Icons.Filled.Star,
    "star.fill" to Icons.Filled.Star,
    "ellipsis.circle.fill" to Icons.Filled.Category,
    "wallet.pass.fill" to Icons.Filled.CreditCard
)

fun iconFor(sf: String): ImageVector = sfToMaterial[sf] ?: Icons.Filled.Category

/** 供分类/账户管理页的图标选择器使用 */
val IconOptions: List<Pair<String, ImageVector>> = sfToMaterial.toList()
