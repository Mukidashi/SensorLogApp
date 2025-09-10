package com.example.sensorlog.ui

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.viewbinding.ViewBinding

abstract class BaseFragment<VB : ViewBinding>(
    private val bindingInflater: (inflater: LayoutInflater) -> VB
) : Fragment() {

    val TAG = this::class.simpleName

    private var _binding: VB? = null

    val binding get() = _binding!!

    open fun setUpViewsAndObserve(view: View) {}

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = bindingInflater.invoke(inflater)
        if(_binding == null) throw java.lang.IllegalArgumentException("Binding can not be null")
        Log.d(TAG, "$TAG onCreateView")
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(TAG, "$TAG onViewCreated")
        setUpViewsAndObserve(view)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d(TAG, "$TAG onDestroyView")
        _binding = null
    }

    fun hideSoftInput(view: View) {
        (view.context?.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(
            view.windowToken,
            0
        )
    }

    fun toast(content: String) {
        Toast.makeText(context, content, Toast.LENGTH_SHORT).show()
    }

}