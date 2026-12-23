package com.kira.kdownloader.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.kira.kdownloader.R;
import com.kira.kdownloader.engine.DownloadChoice;
import com.kira.kdownloader.engine.FormatSelector;
import com.kira.kdownloader.service.DownloadEvents;
import com.kira.kdownloader.util.FormattingKt;

import java.util.Collections;
import java.util.List;
import java.util.Map;

final class FormatAdapter extends RecyclerView.Adapter<FormatAdapter.Holder> {
    interface Listener {
        void onDownload(DownloadChoice choice);
        void onCancel(String processId);
    }

    private static final Object PROGRESS = new Object();

    private final Listener listener;
    private List<DownloadChoice> choices = Collections.emptyList();
    private Map<String, DownloadEvents.State> states = Collections.emptyMap();
    private String sourceUrl = "";
    private DownloadChoice recommended;
    private int maxLines = Integer.MAX_VALUE;

    FormatAdapter(Listener listener) {
        this.listener = listener;
    }

    /** @param maxLines the quality from the settings; the choice that fits it is highlighted */
    void submit(String sourceUrl, List<DownloadChoice> choices, int maxLines,
                Map<String, DownloadEvents.State> states) {
        this.sourceUrl = sourceUrl;
        this.choices = choices;
        this.states = states;
        this.maxLines = maxLines;
        recommended = FormatSelector.preferredVideo(choices, maxLines);
        notifyDataSetChanged();
    }

    void updateStates(Map<String, DownloadEvents.State> states) {
        this.states = states;
        // The payload keeps the same row views, so progress does not flicker or swallow taps.
        notifyItemRangeChanged(0, choices.size(), PROGRESS);
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_format, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        DownloadChoice choice = choices.get(position);
        DownloadEvents.State state = states.get(DownloadEvents.keyOf(sourceUrl, choice.getLabel()));
        boolean active = state != null && state.isActive();
        boolean audio = choice.getKind() == FormatSelector.Kind.AUDIO;
        boolean preferred = choice.equals(recommended);

        holder.icon.setImageResource(audio ? R.drawable.ic_music_note : R.drawable.ic_videocam);
        holder.title.setText(choice.getLabel());
        holder.badge.setVisibility(preferred ? View.VISIBLE : View.GONE);
        holder.badge.setText(maxLines == Integer.MAX_VALUE ? R.string.best : R.string.default_quality);
        String base = audio ? choice.getAudioFormat().getLabel() + " \u00b7 audio only" : "Video + audio";
        String size = FormattingKt.formatBytes(choice.getApproxBytes());
        holder.summary.setText(active ? ProgressText.of(state)
                : size.isEmpty() ? base : base + " \u00b7 ~" + size);

        holder.action.setImageResource(active ? R.drawable.ic_close : R.drawable.ic_download);
        holder.action.setContentDescription(holder.itemView.getContext().getString(
                active ? R.string.cancel_download_of : R.string.download_choice, choice.getLabel()));
        int background = active ? com.google.android.material.R.attr.colorSurfaceContainerHighest
                : preferred ? androidx.appcompat.R.attr.colorPrimary
                : com.google.android.material.R.attr.colorPrimaryContainer;
        int foreground = active ? com.google.android.material.R.attr.colorOnSurface
                : preferred ? com.google.android.material.R.attr.colorOnPrimary
                : com.google.android.material.R.attr.colorOnPrimaryContainer;
        holder.action.setBackgroundTintList(ColorStateList.valueOf(MaterialColors.getColor(holder.action, background)));
        holder.action.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(holder.action, foreground)));

        // A moving bar on a waiting download would suggest that it has started.
        boolean started = active && state.getPhase() != DownloadEvents.Phase.QUEUED;
        holder.progress.setVisibility(started ? View.VISIBLE : View.GONE);
        if (active) {
            boolean indeterminate = ProgressText.isIndeterminate(state);
            setIndeterminate(holder.progress, indeterminate);
            if (!indeterminate) holder.progress.setProgressCompat(state.getPercent(), true);
            holder.action.setOnClickListener(view -> {
                if (state.getProcessId() != null) listener.onCancel(state.getProcessId());
            });
            holder.itemView.setOnClickListener(null);
            holder.itemView.setClickable(false);
        } else {
            holder.action.setOnClickListener(view -> listener.onDownload(choice));
            holder.itemView.setOnClickListener(view -> listener.onDownload(choice));
        }
    }

    /** Material throws when a visible bar is switched to indeterminate, so it is hidden meanwhile. */
    static void setIndeterminate(LinearProgressIndicator bar, boolean indeterminate) {
        if (bar.isIndeterminate() == indeterminate) return;
        int visibility = bar.getVisibility();
        bar.setVisibility(View.INVISIBLE);
        bar.setIndeterminate(indeterminate);
        bar.setVisibility(visibility);
    }

    @Override public int getItemCount() { return choices.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        private final ImageView icon;
        private final TextView title;
        private final TextView badge;
        private final TextView summary;
        private final ImageButton action;
        private final LinearProgressIndicator progress;

        Holder(View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.format_icon);
            title = itemView.findViewById(R.id.format_title);
            badge = itemView.findViewById(R.id.format_badge);
            summary = itemView.findViewById(R.id.format_summary);
            action = itemView.findViewById(R.id.format_action);
            progress = itemView.findViewById(R.id.format_progress);
        }
    }
}
