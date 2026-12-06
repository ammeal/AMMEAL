package com.ammeal.widget.di

import android.content.Context
import com.ammeal.widget.data.local.MealDataStore
import com.ammeal.widget.data.remote.YonamMealService
import com.ammeal.widget.data.remote.YonamMenuParser
import com.ammeal.widget.data.repository.MealRepository

class AppContainer(context: Context) {
    val dataStore = MealDataStore(context.applicationContext)
    private val mealService = YonamMealService()
    private val menuParser = YonamMenuParser()
    val mealRepository = MealRepository(mealService, menuParser, dataStore)
}
