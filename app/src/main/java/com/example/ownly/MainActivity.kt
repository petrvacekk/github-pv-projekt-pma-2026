package com.example.ownly

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.ownly.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        if (savedInstanceState == null) {
            showFragment(HomeFragment())
        } else {
            selectNavigation(supportFragmentManager.findFragmentById(R.id.fragment_container))
        }

        binding.buttonHome.setOnClickListener { showFragment(HomeFragment()) }
        binding.buttonWardrobe.setOnClickListener { showFragment(WardrobeFragment()) }
        binding.buttonOutfits.setOnClickListener { showFragment(OutfitsFragment()) }
    }

    private fun selectNavigation(fragment: Fragment?) {
        binding.buttonHome.isSelected = fragment is HomeFragment
        binding.buttonWardrobe.isSelected = fragment is WardrobeFragment
        binding.buttonOutfits.isSelected = fragment is OutfitsFragment
    }

    private fun showFragment(fragment: Fragment) {
        selectNavigation(fragment)
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }
}
