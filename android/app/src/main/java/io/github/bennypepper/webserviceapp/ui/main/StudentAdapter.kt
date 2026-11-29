package io.github.bennypepper.webserviceapp.ui.main

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import io.github.bennypepper.webserviceapp.data.model.Student
import io.github.bennypepper.webserviceapp.data.model.StudentInitials
import io.github.bennypepper.webserviceapp.databinding.ItemStudentBinding

class StudentAdapter(
    private val onStudentClick: (Student) -> Unit
) : ListAdapter<Student, StudentAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemStudentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding, onStudentClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        private val binding: ItemStudentBinding,
        private val onStudentClick: (Student) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(student: Student) {
            binding.tvName.text = student.name
            binding.tvMajor.text = student.major
            binding.tvNim.text = student.nim
            binding.tvAvatarInitials.text = StudentInitials.fromName(student.name)

            if (student.photoUrl.isNotBlank()) {
                binding.ivAvatarPhoto.visibility = View.VISIBLE
                binding.tvAvatarInitials.visibility = View.INVISIBLE
                Glide.with(binding.ivAvatarPhoto)
                    .load(student.photoUrl)
                    .centerCrop()
                    .listener(object : RequestListener<Drawable> {
                        override fun onLoadFailed(
                            e: GlideException?,
                            model: Any?,
                            target: Target<Drawable>,
                            isFirstResource: Boolean
                        ): Boolean {
                            binding.ivAvatarPhoto.visibility = View.GONE
                            binding.tvAvatarInitials.visibility = View.VISIBLE
                            return true
                        }

                        override fun onResourceReady(
                            resource: Drawable,
                            model: Any,
                            target: Target<Drawable>?,
                            dataSource: DataSource,
                            isFirstResource: Boolean
                        ): Boolean = false
                    })
                    .into(binding.ivAvatarPhoto)
            } else {
                Glide.with(binding.ivAvatarPhoto).clear(binding.ivAvatarPhoto)
                binding.ivAvatarPhoto.visibility = View.GONE
                binding.tvAvatarInitials.visibility = View.VISIBLE
            }

            binding.cardStudent.setOnClickListener { onStudentClick(student) }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Student>() {
            override fun areItemsTheSame(oldItem: Student, newItem: Student): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: Student, newItem: Student): Boolean =
                oldItem == newItem
        }
    }
}
