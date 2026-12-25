package com.michael.battleshipgame.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import androidx.appcompat.widget.AppCompatTextView;

/**
 * A single rendered board coordinate.
 *
 * <p>State determines both color and text; a miss is drawn as a canvas X so it remains legible
 * without relying on a font glyph.
 */
public class BoardCell extends AppCompatTextView {

  private static final int BORDER_WIDTH_PX = 1;

  /** Visual states used to render model and interaction feedback. */
  public enum State {
    EMPTY,
    SHIP,
    MISS,
    PENDING,
    HIT,
    DEAD,
    PREVIEW_VALID,
    PREVIEW_INVALID
  }

  private State state;
  private final Paint missPaint;
  private final Paint targetMarkerPaint;
  private final Paint targetMarkerOutlinePaint;
  private final float missHalfSizeScale;
  private boolean targetMarkerVisible;
  private float targetMarkerAlpha;
  private ValueAnimator targetMarkerAnimator;

  /** Creates a player-style cell. */
  public BoardCell(Context context) {
    this(context, false);
  }

  /** Creates a cell, using slightly larger enemy-board miss markers. */
  public BoardCell(Context context, boolean enemyBoard) {
    super(context);
    state = State.EMPTY;
    targetMarkerVisible = false;
    targetMarkerAlpha = 0f;
    missPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    missPaint.setColor(Color.WHITE);
    missPaint.setStyle(Paint.Style.STROKE);
    missPaint.setStrokeCap(Paint.Cap.ROUND);
    targetMarkerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    targetMarkerPaint.setColor(Color.rgb(26, 52, 72));
    targetMarkerPaint.setStyle(Paint.Style.FILL);
    targetMarkerOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    targetMarkerOutlinePaint.setColor(Color.rgb(20, 45, 60));
    targetMarkerOutlinePaint.setStyle(Paint.Style.STROKE);
    targetMarkerOutlinePaint.setStrokeWidth(getResources().getDisplayMetrics().density);
    missHalfSizeScale = enemyBoard ? 0.14f : 0.13f;
    missPaint.setStrokeWidth(
        getResources().getDisplayMetrics().density * (enemyBoard ? 2.0f : 1.25f));
    setGravity(Gravity.CENTER);
    setTextSize(18);
    setClickable(true);
    setPadding(0, 0, 0, 0);
    setMinWidth(0);
    setMinHeight(0);
    updateAppearance();
  }

  @Override
  protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    if (targetMarkerAlpha > 0f && state == State.EMPTY) {
      float radius = Math.min(getWidth(), getHeight()) * 0.14f;
      float centerX = getWidth() / 2f;
      float centerY = getHeight() / 2f;
      int alpha = Math.round(255f * targetMarkerAlpha);
      targetMarkerPaint.setAlpha(alpha);
      targetMarkerOutlinePaint.setAlpha(alpha);
      canvas.drawCircle(centerX, centerY, radius, targetMarkerPaint);
      canvas.drawCircle(centerX, centerY, radius, targetMarkerOutlinePaint);
      targetMarkerPaint.setAlpha(255);
      targetMarkerOutlinePaint.setAlpha(255);
    }
    if (state != State.MISS) {
      return;
    }
    float centerX = getWidth() / 2f;
    float centerY = getHeight() / 2f;
    float halfSize = Math.min(getWidth(), getHeight()) * missHalfSizeScale;
    canvas.drawLine(
        centerX - halfSize, centerY - halfSize, centerX + halfSize, centerY + halfSize, missPaint);
    canvas.drawLine(
        centerX + halfSize, centerY - halfSize, centerX - halfSize, centerY + halfSize, missPaint);
  }

  /** Applies a visual state and immediately refreshes its appearance. */
  public void setState(State state) {
    this.state = state;
    updateAppearance();
  }

  /** Returns the state currently represented by this view. */
  public State getState() {
    return state;
  }

  /** Shows or hides the target marker on an untouched cell. */
  public void setTargetMarkerVisible(boolean visible) {
    if (targetMarkerVisible == visible) {
      return;
    }
    targetMarkerVisible = visible;
    if (targetMarkerAnimator != null) {
      targetMarkerAnimator.cancel();
    }
    targetMarkerAnimator = ValueAnimator.ofFloat(targetMarkerAlpha, visible ? 1f : 0f);
    targetMarkerAnimator.setDuration(160L);
    targetMarkerAnimator.addUpdateListener(
        animator -> {
          targetMarkerAlpha = (float) animator.getAnimatedValue();
          invalidate();
        });
    targetMarkerAnimator.start();
  }

  private void updateAppearance() {
    GradientDrawable background = createCellBackground();
    setBackground(background);
    setTextColor(Color.WHITE);
    switch (state) {
      case EMPTY:
        setText("");
        break;
      case SHIP:
        setText("");
        break;
      case MISS:
        setText("");
        break;
      case PENDING:
        setText("•");
        break;
      case HIT:
        setText("");
        break;
      case DEAD:
        setText("");
        break;
      case PREVIEW_VALID:
        setText("");
        break;
      case PREVIEW_INVALID:
        setText("");
        break;
    }
  }

  private GradientDrawable createCellBackground() {
    GradientDrawable background = new GradientDrawable();
    background.setColor(getBackgroundColor());
    background.setStroke(BORDER_WIDTH_PX, Color.BLACK);
    return background;
  }

  private int getBackgroundColor() {
    switch (state) {
      case SHIP:
        return Color.rgb(165, 140, 100);
      case MISS:
        return Color.rgb(80, 130, 160);
      case PENDING:
        return Color.rgb(210, 160, 40);
      case HIT:
        return Color.RED;
      case DEAD:
        return Color.rgb(120, 0, 0);
      case PREVIEW_VALID:
        return Color.rgb(40, 170, 80);
      case PREVIEW_INVALID:
        return Color.rgb(200, 60, 60);
      case EMPTY:
      default:
        return Color.rgb(40, 80, 110);
    }
  }
}
