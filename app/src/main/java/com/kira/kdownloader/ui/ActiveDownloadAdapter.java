package com.kira.kdownloader.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.kira.kdownloader.R;
import com.kira.kdownloader.service.DownloadEvents;

import java.util.Collections;
import java.util.List;

final class ActiveDownloadAdapter extends RecyclerView.Adapter<ActiveDownloadAdapter.Holder> {
    interface CancelListener { void onCancel(String processId); }

    private static final Object PROGRESS = new Object();

    private final CancelListener listener;
    private List<DownloadEvents.State> downloads = Collections.emptyList();

    ActiveDownloadAdapter(CancelListener listener) { this.listener = listener; }

    void submit(List<DownloadEvents.State> downloads) {
        boolean sameRows = this.downloads.size() == downloads.size();
        this.downloads = downloads;
        if (sameRows) notifyItemRangeChanged(0, downloads.size(), PROGRESS);
        else notifyDataSetChanged();
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_active_download, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        DownloadEvents.State state = downloads.get(position);
        boolean indeterminate = ProgressText.isIndeterminate(state);
        holder.title.setText(state.getTitle());
        holder.status.setText(indeterminate ? ProgressText.of(state)
                : state.getPercent() + "% \u00b7 " + ProgressText.of(state));
        FormatAdapter.setIndeterminate(holder.progress, indeterminate);
        if (!indeterminate) holder.progress.setProgressCompat(state.getPercent(), true);
        holder.cancel.setEnabled(state.getProcessId() != null);
        holder.cancel.setOnClickListener(view -> {
            if (state.getProcessId() != null) listener.onCancel(state.getProcessId());
        });
    }

    @Override public int getItemCount() { return downloads.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final TextView status;
        private final ImageButton cancel;
        private final LinearProgressIndicator progress;

        Holder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.download_title);
            status = itemView.findViewById(R.id.download_status);
            cancel = itemView.findViewById(R.id.cancel_download);
            progress = itemView.findViewById(R.id.download_progress);
        }
    }
}
