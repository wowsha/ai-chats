package com.wowsha.repilot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The main screen: Explore and History tabs, with Add character in the bar. */
@Composable
fun MainScreen(nav: Nav) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(Modifier.weight(1f)) {
            if (nav.tab == 0) ExploreTab(nav) else HomeScreen(nav)
        }
        NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
            NavigationBarItem(
                selected = nav.tab == 0,
                onClick = { nav.tab = 0 },
                icon = { Icon(Icons.Default.Search, contentDescription = null) },
                label = { Text("Explore") }
            )
            NavigationBarItem(
                selected = nav.tab == 1,
                onClick = { nav.tab = 1 },
                icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                label = { Text("History") }
            )
            NavigationBarItem(
                selected = false,
                onClick = { nav.push(Screen.EditCharacter(null)) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                label = { Text("Add character") }
            )
        }
    }
}
