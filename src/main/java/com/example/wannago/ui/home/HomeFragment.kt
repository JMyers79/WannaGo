package com.example.wannago.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.wannago.R
import com.example.wannago.databinding.FragmentHomeBinding

/** Home page: logo, intro text, and direct links to the map screens. */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Links straight to the map screens without going through the drawer.
        binding.btnStart.setOnClickListener {
            findNavController().navigate(R.id.nav_wanna_go)
        }
        binding.btnBeenThere.setOnClickListener {
            findNavController().navigate(R.id.nav_been_there)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
