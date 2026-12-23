package com.kira.kdownloader.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.kira.kdownloader.R;
import com.kira.kdownloader.data.DownloadEntity;
import com.kira.kdownloader.data.DownloadStatus;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

final class HistoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    interface Listener {
        void onOpen(DownloadEntity download);
        void onDetails(DownloadEntity download);
    }

    private static final int HEADER = 0;
    private static final int DOWNLOAD = 1;
    private final Listener listener;
    private final List<Object> items = new ArrayList<>();

    HistoryAdapter(Listener listener) { this.listener = listener; }

    void submit(List<DownloadEntity> downloads) {
        items.clear();
        String lastBucket = null;
        for (DownloadEntity download : downloads) {
            String bucket = dateBucket(download.getCreatedAt());
            if (!bucket.equals(lastBucket)) {
                items.add(bucket);
                lastBucket = bucket;
            }
            items.add(download);
        }
        notifyDataSetChanged();
    }

    DownloadEntity downloadAt(int position) {
        if (position < 0 || position >= items.size()) return null;
        Object item = items.get(position);
        return item instanceof DownloadEntity ? (DownloadEntity) item : null;
    }

    @Override public int getItemViewType(int position) {
        return items.get(position) instanceof String ? HEADER : DOWNLOAD;
    }

    @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (type == HEADER) return new HeaderHolder(inflater.inflate(R.layout.item_history_header, parent, false));
        return new DownloadHolder(inflater.inflate(R.layout.item_history, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder raw, int position) {
        Object item = items.get(position);
        if (raw instanceof HeaderHolder) {
            ((HeaderHolder) raw).text.setText((String) item);
            return;
        }
        DownloadEntity download = (DownloadEntity) item;
        DownloadHolder holder = (DownloadHolder) raw;
        holder.title.setText(download.getTitle());
        holder.meta.setText(download.getFormatLabel() + " · "
                + shortDate(holder.itemView.getContext(), download.getCreatedAt()));
        bindStatus(holder.status, download.getStatus());
        bindThumbnail(holder.thumbnail, download);
        holder.itemView.setOnClickListener(view -> {
            if (download.getStatus() == DownloadStatus.COMPLETED && download.getFileUri() != null) {
                listener.onOpen(download);
            }
        });
        holder.itemView.setOnLongClickListener(view -> {
            listener.onDetails(download);
            return true;
        });
        holder.actions.setOnClickListener(view -> listener.onDetails(download));
    }

    /** Only the time for today, which the group title already names, and no year for this year. */
    private static String shortDate(Context context, long time) {
        int flags = DateUtils.FORMAT_SHOW_TIME;
        if (!DateUtils.isToday(time)) flags |= DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH;
        return DateUtils.formatDateTime(context, time, flags);
    }

    @Override public int getItemCount() { return items.size(); }

    private static void bindStatus(TextView view, DownloadStatus status) {
        String label;
        int backgroundAttr;
        int contentAttr;
        if (status == DownloadStatus.COMPLETED) {
            label = "Completed";
            backgroundAttr = R.attr.statusSuccessContainer;
            contentAttr = R.attr.colorOnStatusSuccessContainer;
        } else if (status == DownloadStatus.RUNNING) {
            label = "In progress";
            backgroundAttr = com.google.android.material.R.attr.colorPrimaryContainer;
            contentAttr = com.google.android.material.R.attr.colorOnPrimaryContainer;
        } else {
            label = "Failed";
            backgroundAttr = com.google.android.material.R.attr.colorErrorContainer;
            contentAttr = com.google.android.material.R.attr.colorOnErrorContainer;
        }
        view.setText(label);
        view.setTextColor(MaterialColors.getColor(view, contentAttr));
        Drawable background = view.getBackground().mutate();
        background.setTint(MaterialColors.getColor(view, backgroundAttr));
        view.setBackground(background);
        int icon = status == DownloadStatus.COMPLETED ? R.drawable.ic_check_circle
                : status == DownloadStatus.RUNNING ? R.drawable.ic_download : R.drawable.ic_error_outline;
        Drawable statusIcon = view.getContext().getDrawable(icon).mutate();
        int size = Math.round(12 * view.getResources().getDisplayMetrics().density);
        statusIcon.setBounds(0, 0, size, size);
        view.setCompoundDrawableTintList(ColorStateList.valueOf(MaterialColors.getColor(view, contentAttr)));
        view.setCompoundDrawablePadding(Math.round(4 * view.getResources().getDisplayMetrics().density));
        view.setCompoundDrawables(statusIcon, null, null, null);
    }

    private static void bindThumbnail(ImageView view, DownloadEntity download) {
        boolean audio = "AUDIO".equalsIgnoreCase(download.getKind());
        ThumbnailBinder.bind(view, download.getId(), "history:" + download.getId(),
                download.getThumbnailUrl(), download.getFileUri(), audio,
                audio ? R.drawable.placeholder_audio : R.drawable.placeholder_video, 128);
    }

    private static String dateBucket(long createdAt) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        long today = calendar.getTimeInMillis();
        long day = 86_400_000L;
        if (createdAt >= today) return "Today";
        if (createdAt >= today - day) return "Yesterday";
        if (createdAt >= today - 7L * day) return "Earlier this week";
        return "Earlier";
    }

    private static final class HeaderHolder extends RecyclerView.ViewHolder {
        private final TextView text;
        HeaderHolder(View view) { super(view); text = view.findViewById(R.id.history_header); }
    }

    private static final class DownloadHolder extends RecyclerView.ViewHolder {
        private final ImageView thumbnail;
        private final TextView title, status, meta;
        private final ImageButton actions;
        DownloadHolder(View view) {
            super(view);
            thumbnail = view.findViewById(R.id.history_thumbnail);
            title = view.findViewById(R.id.history_title);
            status = view.findViewById(R.id.history_status);
            meta = view.findViewById(R.id.history_meta);
            actions = view.findViewById(R.id.history_actions);
        }
    }
}
