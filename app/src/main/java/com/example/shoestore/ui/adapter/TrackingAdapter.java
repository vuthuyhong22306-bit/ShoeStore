package com.example.shoestore.ui.adapter;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.shoestore.R;
import com.example.shoestore.databinding.ItemTrackingMilestoneBinding;
import com.example.shoestore.model.TrackingItem;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TrackingAdapter extends RecyclerView.Adapter<TrackingAdapter.TrackingViewHolder> {
    private List<TrackingItem> milestones = new ArrayList<>();

    public void setMilestones(List<TrackingItem> list) {
        this.milestones.clear();
        if (list != null) {
            this.milestones.addAll(list);
            Collections.sort(this.milestones, (o1, o2) -> Long.compare(o2.getTime(), o1.getTime()));
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TrackingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTrackingMilestoneBinding binding = ItemTrackingMilestoneBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new TrackingViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull TrackingViewHolder holder, int position) {
        holder.bind(milestones.get(position), position, getItemCount());
    }

    @Override
    public int getItemCount() {
        return milestones.size();
    }

    class TrackingViewHolder extends RecyclerView.ViewHolder {
        private final ItemTrackingMilestoneBinding binding;

        public TrackingViewHolder(ItemTrackingMilestoneBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(TrackingItem item, int position, int totalCount) {
            binding.tvMilestoneTitle.setText(item.getMessage() != null ? item.getMessage() : "");

            if (item.getTime() > 0) {
                SimpleDateFormat sdf = new SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale.getDefault());
                binding.tvMilestoneTime.setText(sdf.format(new Date(item.getTime())));
                binding.tvMilestoneTime.setVisibility(View.VISIBLE);
            } else {
                binding.tvMilestoneTime.setVisibility(View.GONE);
            }

            if (item.getDescription() != null && !item.getDescription().trim().isEmpty()) {
                binding.tvMilestoneDesc.setText(item.getDescription());
                binding.tvMilestoneDesc.setVisibility(View.VISIBLE);
            } else {
                binding.tvMilestoneDesc.setVisibility(View.GONE);
            }

            // Topmost item (position 0) is the current/newest milestone
            if (position == 0) {
                binding.ivMilestoneDot.setImageResource(R.drawable.ic_tracking_current_red);
                binding.tvMilestoneTitle.setTextColor(Color.parseColor("#C4111F"));
                binding.lineTop.setVisibility(View.INVISIBLE);
            } else {
                binding.ivMilestoneDot.setImageResource(R.drawable.ic_tracking_check_red);
                binding.tvMilestoneTitle.setTextColor(Color.parseColor("#1C1C1E"));
                binding.lineTop.setVisibility(View.VISIBLE);
            }

            // Bottom-most item (last) hides the line below it
            if (position == totalCount - 1) {
                binding.lineBottom.setVisibility(View.INVISIBLE);
            } else {
                binding.lineBottom.setVisibility(View.VISIBLE);
            }
        }
    }
}
