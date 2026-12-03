package com.example.tastequest.ui.main

import android.view.View

interface MainHost {
    fun openNewFoodEditor()
    fun openFoodDetail(entryId: Long, sharedView: View? = null)
    fun navigateToHistory()
    fun signOut()
}

interface RefreshableTab {
    fun refreshContent()
}
