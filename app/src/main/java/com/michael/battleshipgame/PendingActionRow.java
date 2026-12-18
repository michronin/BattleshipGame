package com.michael.battleshipgame;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Builds a consistent username-and-actions row for incoming requests. */
public final class PendingActionRow {
    private PendingActionRow() {
    }

    public static TextView add(Context context, LinearLayout container, String username,
                               View.OnClickListener acceptAction,
                               View.OnClickListener rejectAction) {
        View row = LayoutInflater.from(context)
                .inflate(R.layout.pending_action_row, container, false);
        TextView usernameView = row.findViewById(R.id.pendingActionUsername);
        usernameView.setText(username);
        row.findViewById(R.id.acceptPendingActionButton).setOnClickListener(acceptAction);
        row.findViewById(R.id.rejectPendingActionButton).setOnClickListener(rejectAction);
        container.addView(row);
        return usernameView;
    }
}
