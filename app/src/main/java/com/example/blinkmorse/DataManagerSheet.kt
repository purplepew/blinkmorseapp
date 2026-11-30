package com.example.blinkmorse

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.io.File

fun showDataManagerBottomSheet(context: Context) {
    val bottomSheetDialog = BottomSheetDialog(context)
    val view = LayoutInflater.from(context).inflate(R.layout.layout_data_manager, null)
    bottomSheetDialog.setContentView(view)

    // Ensure camera background is visible
    bottomSheetDialog.window?.setDimAmount(0f)

    val cbSelectAll = view.findViewById<CheckBox>(R.id.cbSelectAll)
    val btnShareSelected = view.findViewById<android.widget.Button>(R.id.btnShareSelected)
    val btnDeleteSelected = view.findViewById<android.widget.Button>(R.id.btnDeleteSelected)
    val llFileList = view.findViewById<LinearLayout>(R.id.llFileList)
    val btnClose = view.findViewById<ImageButton>(R.id.btnCloseManager)

    btnClose.setOnClickListener { bottomSheetDialog.dismiss() }

    fun loadFiles() {
        llFileList.removeAllViews()
        val dir = File(context.filesDir, "logs")
        if (!dir.exists()) {
            dir.mkdirs()
        }

        val files = dir.listFiles { _, name -> name.endsWith(".csv") }
            ?.sortedByDescending { it.name } ?: emptyList()

        val checkBoxes = mutableListOf<CheckBox>()
        val fileMap = mutableMapOf<CheckBox, File>()

        for (file in files) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 24, 0, 24)
            }

            val cb = CheckBox(context).apply {
                buttonTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = 16
                }
            }

            val iconView = android.widget.ImageView(context).apply {
                setImageResource(R.drawable.ic_test_data)
                layoutParams = LinearLayout.LayoutParams(64, 64).apply {
                    marginEnd = 32
                }
                setColorFilter(Color.WHITE)
            }

            val tvFileName = TextView(context).apply {
                text = file.name
                setTextColor(Color.WHITE)
                textSize = 16f
                setTypeface(null, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }

            checkBoxes.add(cb)
            fileMap[cb] = file

            val btnShare = ImageButton(context).apply {
                setImageResource(android.R.drawable.ic_menu_share)
                setBackgroundColor(Color.TRANSPARENT)
                setColorFilter(Color.WHITE)
                setPadding(16, 16, 16, 16)
                setOnClickListener {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Data"))
                }
            }

            row.addView(cb)
            row.addView(iconView)
            row.addView(tvFileName)
            row.addView(btnShare)
            llFileList.addView(row)
        }

        cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
            checkBoxes.forEach { it.isChecked = isChecked }
        }

        btnShareSelected.setOnClickListener {
            val selectedFiles = checkBoxes.filter { it.isChecked }.mapNotNull { fileMap[it] }
            if (selectedFiles.isNotEmpty()) {
                val uris = selectedFiles.map {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        it
                    )
                }
                val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "text/csv"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share Selected Data"))
            } else {
                Toast.makeText(context, "No files selected", Toast.LENGTH_SHORT).show()
            }
        }

        btnDeleteSelected.setOnClickListener {
            val selectedFiles = checkBoxes.filter { it.isChecked }.mapNotNull { fileMap[it] }
            if (selectedFiles.isNotEmpty()) {
                selectedFiles.forEach { it.delete() }
                cbSelectAll.isChecked = false
                loadFiles()
                Toast.makeText(
                    context,
                    "Deleted ${selectedFiles.size} files",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    loadFiles()

    bottomSheetDialog.setOnShowListener { dialog ->
        val d = dialog as BottomSheetDialog
        val bottomSheet = d.findViewById<android.view.View>(
            com.google.android.material.R.id.design_bottom_sheet
        )
        bottomSheet?.let {
            val behavior = com.google.android.material.bottomsheet.BottomSheetBehavior.from(it)
            val displayMetrics = context.resources.displayMetrics
            val screenHeight = displayMetrics.heightPixels
            behavior.maxHeight = (screenHeight * 0.45).toInt()
            behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        }
    }

    bottomSheetDialog.show()
}
