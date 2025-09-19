package com.multitrack.ui.edit;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.PointF;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import com.multitrack.R;
import com.multitrack.api.SdkEntry;
import com.multitrack.utils.Utils;
import com.vecore.base.lib.utils.CoreUtils;

import java.util.ArrayList;
import java.util.Locale;

import androidx.annotation.Nullable;

/**
 * 视频拖拽
 */
public class EditDragMediaView extends View implements IEditDrag {

    private static final String TAG = "EditDragMediaView";

    /**
     * 缩放比例区间
     */
    public static final float MAX_SCALE = 6.0f;
    public static final float MIN_SCALE = 0.05f;

    /**
     * 角度启用
     */
    private static final int ANGLE_ENABLED = 30;
    private static final int CORRECT_DISTANCE = 15;//矫正角度差值
    private static final int CORRECT_ANGLE = 90;//是90整数倍
    private static final int ANGLE_DOWN = 5;//矫正差值
    private static final int ANGLE_UP = 85;//范围

    private Context mContext;
    /**
     * 偏移
     */
    private float mTranX = 0, mTranY = 0;
    /**
     * 显示的区域 单位：像素
     */
    private RectF mShowRect;
    private final RectF mDrawRectF = new RectF();
    /**
     * 内外阴影
     */
    private Paint mShadowPaint;
    /**
     * 旋转角度
     */
    private float mAngle = 0;
    /**
     * 笔
     */
    private Paint mPaint;
    private Matrix mMatrix;
    private Paint mTextPain;
    /**
     * 锁定
     */
    private boolean mLockAngle = false;//角度
    private boolean mLockSize = false;//大小
    /**
     * 显示旋转角度
     */
    private boolean mShowAngle = false;
    /**
     * 限制区域
     */
    private boolean mLimitArea = false;
    /**
     * 手势
     */
    private GestureDetector mGestureDetector;

    /**
     * 绘制按键
     */
    private boolean mIsButton = false;
    /**
     * 可以控制图片旋转伸缩的图片
     */
    private Bitmap mControlBitmap;
    private RectF mControlRectF;
    /**
     * 删除图片
     */
    private Bitmap mDeleteBitmap;
    private RectF mDeleteRectF;

    /**
     * 变形
     */
    private boolean mIsMorph = false;
    private boolean mIsMorphEnabled = false;
    private boolean mIsImportMorph = false;
    private final float mMorphValue = 45;
    private final float mMorphValueNew = 70;
    private final RectF mLtRectF = new RectF();
    private final RectF mRtRectF = new RectF();
    private final RectF mRbRectF = new RectF();
    private final RectF mLbRectF = new RectF();
    /**
     * 左上角 顺时针
     */
    private final ArrayList<PointF> mShowPointFList = new ArrayList<>();


    public EditDragMediaView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public EditDragMediaView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        mContext = context;
        mShowRect = new RectF();
        mControlRectF = new RectF();
        mDeleteRectF = new RectF();
        mMatrix = new Matrix();
        // 初始化删除图片
        mDeleteBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.subtitle_effect_delete_new);
        // 初始化控制图片
        mControlBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.subtitle_effect_controller_new);
        mPaint = new Paint();
        mPaint.setAntiAlias(true);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setShadowLayer(20f, 0, 0, context.getResources().getColor(R.color.pad_bg_color));
        mPaint.setStrokeWidth(3);
        if (SdkEntry.getSdkService().getUIConfig().isPad()) {
            mPaint.setColor(context.getResources().getColor(R.color.white));
        } else {
            mPaint.setColor(Color.YELLOW);
        }


        mTextPain = new Paint();
        mTextPain.setAntiAlias(true);
        mTextPain.setColor(Color.WHITE);
        mTextPain.setTextAlign(Paint.Align.CENTER);
        mTextPain.setTextSize(CoreUtils.dip2px(mContext, 16));

        mShadowPaint = new Paint();
        mShadowPaint.setAntiAlias(true);
        mShadowPaint.setColor(context.getResources().getColor(R.color.pad_bg_color_20));
        mShadowPaint.setStyle(Paint.Style.STROKE);
        mShadowPaint.setStrokeWidth(10);

        mGestureDetector = new GestureDetector(mContext, new MyGestureDetector());
    }

    /**
     * 设置偏移距离 相对于左上角原点
     *
     * @param tranX x
     * @param tranY y
     */
    public void setTranX(float tranX, float tranY) {
        mTranX = tranX;
        mTranY = tranY;
    }

    /**
     * 设置显示区域和角度
     */
    public void setData(RectF showRect, float angle) {
        if (showRect != null) {
            mShowRect.set(showRect);
        }
        mAngle = angle;
        mIsMorph = false;
        mIsMorphEnabled = false;
        invalidate();
    }

    /**
     * 显示位置 px
     */
    public RectF getShowRect() {
        return new RectF(mShowRect);
    }

    public float getAngle() {
        return mAngle;
    }

    /**
     * 设置显示区域和角度
     */
    public void setData(ArrayList<PointF> pointFList, float angle) {
        if (mShowPointFList.size() < 4) {
            mShowPointFList.clear();
            mShowPointFList.add(new PointF());
            mShowPointFList.add(new PointF());
            mShowPointFList.add(new PointF());
            mShowPointFList.add(new PointF());
        }
        if (pointFList != null && pointFList.size() > 3) {
            for (int i = 0; i < 4; i++) {
                mShowPointFList.get(i).set(pointFList.get(i));
            }
        }
        mAngle = angle;
        mIsMorph = true;
        invalidate();
    }

    /**
     * 设置角度
     */
    public void setAngle(float angle) {
        mAngle = angle;
        invalidate();
    }

    /**
     * 变形可编辑
     */
    public void setMorphEnabled(boolean morphEnabled) {
        mIsMorphEnabled = morphEnabled;
        invalidate();
    }


    public boolean isImportMorph() {
        return mIsImportMorph;
    }

    public void setImportMorph(boolean importMorph) {
        mIsImportMorph = importMorph;
    }

    /**
     * 重置
     */
    public void reset() {
        mShowRect.set(0, 0, 0, 0);
        if (mShowPointFList.size() > 3) {
            mShowPointFList.get(0).set(0, 0);
            mShowPointFList.get(1).set(0, 0);
            mShowPointFList.get(2).set(0, 0);
            mShowPointFList.get(3).set(0, 0);
        }
        invalidate();
    }

    /**
     * 移动中强制设置位置
     */
    public void setMoveShowRect(float left, float top, float right, float bottom) {
        mShowRect.set(left, top, right, bottom);
        invalidate();
    }


    /**
     * 设置显示角度
     */
    public void setEnabledAngle(boolean showAngle) {
        mShowAngle = showAngle;
    }

    /**
     * 设置锁定角度
     */
    public void setLockAngle(boolean lockAngle) {
        mLockAngle = lockAngle;
    }

    /**
     * 设置锁定大小
     */
    public void setLockSize(boolean lockSize) {
        mLockSize = lockSize;
    }

    /**
     * 限制显示区域
     */
    public void setLimitArea(boolean limitArea) {
        mLimitArea = limitArea;
    }

    /**
     * 绘制按钮
     */
    public void setDrawButton(boolean b) {
        mIsButton = b;
        invalidate();
    }

    /**
     * 设置颜色
     */
    public void setFrameColor(int color) {
        mPaint.setColor(color);
    }


    /**
     * 获取锁定角度
     */
    public boolean isLockAngle() {
        return mLockAngle;
    }

    /**
     * 获取锁定大小
     */
    public boolean isLockSize() {
        return mLockSize;
    }

    /**
     * 中心点坐标
     */
    public PointF getCenter() {
        if (mIsMorph) {
            if (mShowPointFList.size() > 3) {
                PointF lt = mShowPointFList.get(0);
                PointF rt = mShowPointFList.get(1);
                PointF rb = mShowPointFList.get(2);
                PointF lb = mShowPointFList.get(3);

                PointF pointF = getIntersectPoint(lt, rb, rt, lb, true);
                if (pointF != null) {
                    return pointF;
                }
            }
            return new PointF(0, 0);
        } else {
            return new PointF(mShowRect.centerX()
                    + mTranX, mShowRect.centerY() + mTranY);
        }
    }


    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mIsMorph) {
            drawPointF(canvas);
        } else {
            drawRectF(canvas);
        }
        //角度
        if (mShowAngle) {
            canvas.drawText(String.format(Locale.CHINA, "%.0f°", mAngle), getWidth() / 2.0f, 130, mTextPain);
        }

    }
    /**
     * 绘制矩形
     */
    private void drawRectF(Canvas canvas) {
        if (mShowRect.width() <= 0) {
            return;
        }

        //计算四个点的位置
        mMatrix.reset();
        mMatrix.postRotate(mAngle, mShowRect.centerX(), mShowRect.centerY());
        mMatrix.postTranslate(mTranX, mTranY);
        canvas.save();
        canvas.setMatrix(mMatrix);
        float w = 0;
        mDrawRectF.set(mShowRect.left + w, mShowRect.top + w, mShowRect.right - w, mShowRect.bottom - w);
        canvas.drawRect(mDrawRectF, mPaint);
        if (mIsButton) {
            mDeleteRectF.set(mShowRect.left - mDeleteBitmap.getWidth() / 2.0f,
                    mShowRect.top - mDeleteBitmap.getHeight() / 2.0f,
                    mShowRect.left + mDeleteBitmap.getWidth() / 2.0f,
                    mShowRect.top + mDeleteBitmap.getHeight() / 2.0f);
            mControlRectF.set(mShowRect.right - mDeleteBitmap.getWidth() / 2.0f,
                    mShowRect.bottom - mDeleteBitmap.getHeight() / 2.0f,
                    mShowRect.right + mDeleteBitmap.getWidth() / 2.0f,
                    mShowRect.bottom + mDeleteBitmap.getHeight() / 2.0f);
            canvas.drawBitmap(mDeleteBitmap, null, mDeleteRectF, mPaint);
            canvas.drawBitmap(mControlBitmap, null, mControlRectF, mPaint);
        }
        canvas.restore();
    }

    /**
     * 绘制点
     */
    private void drawPointF(Canvas canvas) {
        if (mShowPointFList.size() < 4) {
            return;
        }
        PointF lt = mShowPointFList.get(0);
        PointF rt = mShowPointFList.get(1);
        PointF rb = mShowPointFList.get(2);
        PointF lb = mShowPointFList.get(3);

        //计算四个点的位置
        mMatrix.reset();
        mMatrix.postTranslate(mTranX, mTranY);
        canvas.save();
        canvas.setMatrix(mMatrix);

        //绘制线
        canvas.drawLine(lt.x, lt.y, rt.x, rt.y, mPaint);
        canvas.drawLine(rt.x, rt.y, rb.x, rb.y, mPaint);
        canvas.drawLine(rb.x, rb.y, lb.x, lb.y, mPaint);
        canvas.drawLine(lb.x, lb.y, lt.x, lt.y, mPaint);

        //绘制操作
        if (mIsMorphEnabled) {
            mLtRectF.set(lt.x - mMorphValueNew, lt.y - mMorphValueNew, lt.x + mMorphValueNew, lt.y + mMorphValueNew);
            mRtRectF.set(rt.x - mMorphValueNew, rt.y - mMorphValueNew, rt.x + mMorphValueNew, rt.y + mMorphValueNew);
            mRbRectF.set(rb.x - mMorphValueNew, rb.y - mMorphValueNew, rb.x + mMorphValueNew, rb.y + mMorphValueNew);
            mLbRectF.set(lb.x - mMorphValueNew, lb.y - mMorphValueNew, lb.x + mMorphValueNew, lb.y + mMorphValueNew);
            mPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(lt.x, lt.y, mMorphValue / 2, mPaint);
            canvas.drawCircle(rt.x, rt.y, mMorphValue / 2, mPaint);
            canvas.drawCircle(rb.x, rb.y, mMorphValue / 2, mPaint);
            canvas.drawCircle(lb.x, lb.y, mMorphValue / 2, mPaint);
            mPaint.setStyle(Paint.Style.STROKE);
        }
        canvas.restore();
    }


    /**
     * 临时记录点下时的显示区域
     */
    private final RectF mTempShowRectF = new RectF();
    /**
     * 临时记录的点的位置
     */
    private final ArrayList<PointF> mTempPointFList = new ArrayList<>();
    /**
     * 临时记录点下时的角度
     */
    private float mTempAngle = 0;


    /**
     * 点击时手指坐标
     */
    private final PointF mDownPoint = new PointF();
    /**
     * 是否修正角度
     */
    private boolean mCorrectAngle = false;
    /**
     * 双指缩放开始之间的距离和与X轴角度
     */
    private double mStartLen;
    private int mStartAngle = 0;
    /**
     * 缩放
     */
    private float mScale = 1;

    /**
     * 是否点击、是否是两个手指
     */
    private boolean mTwoPoint = false;

    /**
     * 角度启动
     */
    private boolean mEnabledAngle = false;
    /**
     * 点击到旋转、删除
     */
    private boolean mClickDelete = false;
    private boolean mClickControl = false;
    /**
     * 控制区域
     */
    private boolean mClickLt = false;
    private boolean mClickRt = false;
    private boolean mClickRb = false;
    private boolean mClickLb = false;
    /**
     * 转换后的位置
     */
    private final PointF mConvertPoint = new PointF();

    private final PointF centerPointF = new PointF();

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (mListener == null || (mIsMorph && !mIsMorphEnabled && mIsImportMorph)) {
            return false;
        }
        mGestureDetector.onTouchEvent(event);
        int pointerNum = event.getPointerCount();
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            mListener.onDown();
        }
        if (pointerNum == 2) {
            return touchPointTwo(event);
        } else if (pointerNum == 1) {
            //移动
            return touchPointOne(event);
        }
        return false;
    }

    private boolean touchPointTwo(MotionEvent event) {
        int action = event.getAction();
        //缩放 旋转
        if ((action & MotionEvent.ACTION_MASK)
                == MotionEvent.ACTION_POINTER_DOWN) {
            //点击
            mCorrectAngle = false;
            mTwoPoint = true;
            mTempAngle = mAngle;
            mTempShowRectF.set(mShowRect);
            mStartLen = getDistance(event);
            mStartAngle = getDeg(event);
            mEnabledAngle = false;
        } else if ((action & MotionEvent.ACTION_MASK) == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            //拿起
            mCorrectAngle = false;
            mHandler.removeMessages(MSG_ANGLE);
            mListener.onTouchUp();
            return false;
        } else if (action == MotionEvent.ACTION_MOVE) {
            //移动
            double endLen = getDistance(event);
            //角度复原后重新设置其实数据
            if (mDownPoint.x == -1000 && mDownPoint.y == -1000) {
                mStartLen = endLen;
                mStartAngle = getDeg(event);
                mTempAngle = mAngle;
                mTempShowRectF.set(mShowRect);
                //只是作为恢复的判断
                mDownPoint.set(0, 0);
            }
            // 计算缩放系数
            float newDisf = (float) (endLen / mStartLen);
            if (mCorrectAngle) {
                if (newDisf < 0.7 || newDisf > 1.3) {
                    mHandler.removeMessages(MSG_ANGLE);
                    mCorrectAngle = false;
                    mScale = newDisf;
                } else {
                    mScale = 1;
                }
            } else {
                mScale = newDisf;
            }
            //锁定大小
            if (mLockSize) {
                mScale = 1;
            }

            //计算旋转角度
            int diffAngle = getDeg(event) - mStartAngle;
            if (!mEnabledAngle && Math.abs(diffAngle) > ANGLE_ENABLED) {
                //启动角度
                mEnabledAngle = true;
                mStartAngle = getDeg(event);
                diffAngle = 0;
            }
            if (!mEnabledAngle) {
                diffAngle = 0;
            }
            float angle = mTempAngle + diffAngle;
            if (mCorrectAngle && Math.abs(getDeg(event) - mStartAngle) > CORRECT_DISTANCE) {
                mHandler.removeMessages(MSG_ANGLE);
                mCorrectAngle = false;
            }
            if (mIsMorph) {
                touchTwoPointFMove(angle);
            } else {
                touchTwoRectFMove(angle);
            }
        }
        invalidate();
        return true;
    }

    private boolean touchPointOne(MotionEvent event) {
        int action = event.getAction();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchOneDown(event);
                break;
            case MotionEvent.ACTION_MOVE:
                if (mTwoPoint) {
                    return false;
                }
                if (mClickDelete) {
                    mListener.onDelete();
                } else if (mClickControl) {
                    touchOneControl(event);
                } else if (mClickLt || mClickRt || mClickRb || mClickLb) {
                    touchOnePointFControl(event);
                } else {
                    touchOneMove(event);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                //抬起手指 整体移动
                if (mTwoPoint) {
                    invalidate();
                    return false;
                }
                mListener.onTouchUp();
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    /**
     * 两个手指缩放
     */
    private void touchTwoPointFMove(float angle) {
        PointF lt = mTempPointFList.get(0);
        PointF rt = mTempPointFList.get(1);
        PointF rb = mTempPointFList.get(2);
        PointF lb = mTempPointFList.get(3);

        PointF pointF = getIntersectPoint(lt, rb, rt, lb, true);
        if (pointF != null) {
            mAngle = angle;
            mMatrix.reset();
            mMatrix.postScale(mScale, mScale, pointF.x, pointF.y);
            mMatrix.postRotate(angle - mTempAngle, pointF.x, pointF.y);
            float[] dst = new float[2];
            float[] src = new float[]{lt.x, lt.y};
            mMatrix.mapPoints(dst, src);
            mShowPointFList.get(0).set(dst[0], dst[1]);

            src = new float[]{rt.x, rt.y};
            mMatrix.mapPoints(dst, src);
            mShowPointFList.get(1).set(dst[0], dst[1]);

            src = new float[]{rb.x, rb.y};
            mMatrix.mapPoints(dst, src);
            mShowPointFList.get(2).set(dst[0], dst[1]);

            src = new float[]{lb.x, lb.y};
            mMatrix.mapPoints(dst, src);
            mShowPointFList.get(3).set(dst[0], dst[1]);

            mListener.onPointFChange(mShowPointFList, mAngle);
        }
    }

    /**
     * 两个手指缩放
     */
    private void touchTwoRectFMove(float angle) {
        float containerWidth = mListener.getWidth();
        float containerHeight = mListener.getHeight();
        //锁定角度
        if (mLockAngle) {
            angle = mTempAngle;
        } else {
            //如果角度 相差5  是90整数倍
            if (!mCorrectAngle && Math.abs(mAngle % CORRECT_ANGLE)
                    >= ANGLE_DOWN && Math.abs(mAngle % CORRECT_ANGLE)
                    <= ANGLE_UP && (Math.abs(angle % CORRECT_ANGLE)
                    < ANGLE_DOWN || Math.abs(angle % CORRECT_ANGLE)
                    > ANGLE_UP)) {
                int newAngle = (int) angle;
                if (newAngle > 0) {
                    if (newAngle % CORRECT_ANGLE < ANGLE_DOWN) {
                        newAngle = newAngle / CORRECT_ANGLE * CORRECT_ANGLE;
                    } else if (newAngle % CORRECT_ANGLE > ANGLE_UP) {
                        newAngle = newAngle / CORRECT_ANGLE * CORRECT_ANGLE + CORRECT_ANGLE;
                    }
                } else {
                    if (newAngle % CORRECT_ANGLE > -ANGLE_DOWN) {
                        newAngle = newAngle / CORRECT_ANGLE * CORRECT_ANGLE;
                    } else if (newAngle % CORRECT_ANGLE < -ANGLE_UP) {
                        newAngle = newAngle / CORRECT_ANGLE * CORRECT_ANGLE - CORRECT_ANGLE;
                    }
                }
                //触发震动
                vibration();
                //矫正角度
                mCorrectAngle = true;
                mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                mDownPoint.set(-1000, -1000);
                //最终角度和大小
                mAngle = newAngle % 360;
                mMatrix.reset();
                mMatrix.postScale(mScale, mScale, mTempShowRectF.centerX(), mTempShowRectF.centerY());
                mMatrix.mapRect(mShowRect, mTempShowRectF);
                mListener.onRectChange(mShowRect, mAngle);
            }
        }
        if (!mCorrectAngle) {
            //最终角度和大小
            boolean sizeWCorrect = Math.abs(mShowRect.width() - containerWidth) > CORRECT_ANGLE;
            boolean sizeHCorrect = Math.abs(mShowRect.height() - containerHeight) > CORRECT_ANGLE;
            boolean sizeWCorrect2 = Math.abs(mShowRect.width() - containerHeight) > CORRECT_ANGLE;
            boolean sizeHCorrect2 = Math.abs(mShowRect.height() - containerWidth) > CORRECT_ANGLE;
            mAngle = angle % 360;
            mMatrix.reset();
            mMatrix.postScale(mScale, mScale, mTempShowRectF.centerX(), mTempShowRectF.centerY());
            mMatrix.mapRect(mShowRect, mTempShowRectF);
            //限制缩放范围
            float asp = mShowRect.width() / mShowRect.height();
            if (mShowRect.width() < MIN_SCALE * containerWidth) {
                //缩小到最小
                float width = MIN_SCALE * containerWidth;
                mShowRect.set(mShowRect.centerX() - width / 2,
                        mShowRect.centerY() - width / asp / 2,
                        mShowRect.centerX() + width / 2,
                        mShowRect.centerY() + width / asp / 2);
            } else if (mShowRect.height() < MIN_SCALE * containerHeight) {
                float height = MIN_SCALE * containerHeight;
                mShowRect.set(mShowRect.centerX() - height * asp / 2,
                        mShowRect.centerY() - height / 2,
                        mShowRect.centerX() + height * asp / 2,
                        mShowRect.centerY() + height / 2);
            } else if (mShowRect.width() > MAX_SCALE * containerWidth) {
                float width = MAX_SCALE * containerWidth;
                mShowRect.set(mShowRect.centerX() - width / 2,
                        mShowRect.centerY() - width / asp / 2,
                        mShowRect.centerX() + width / 2,
                        mShowRect.centerY() + width / asp / 2);
            } else if (mShowRect.height() > MAX_SCALE * containerHeight) {
                float height = MAX_SCALE * containerHeight;
                mShowRect.set(mShowRect.centerX() - height * asp / 2,
                        mShowRect.centerY() - height / 2,
                        mShowRect.centerX() + height * asp / 2,
                        mShowRect.centerY() + height / 2);
            }
            //矫正宽高=
            if (Math.abs(mAngle) == 0 || Math.abs(mAngle) == 180) {
                if (sizeWCorrect && Math.abs(mShowRect.width() - containerWidth) < CORRECT_ANGLE) {
                    float differenceW = (mShowRect.width() - containerWidth) / 2;
                    float differenceH = (mShowRect.height() - containerWidth
                            / (mShowRect.width() / mShowRect.height())) / 2;
                    mShowRect.left = mShowRect.left + differenceW;
                    mShowRect.right = mShowRect.right - differenceW;
                    mShowRect.top = mShowRect.top + differenceH;
                    mShowRect.bottom = mShowRect.bottom - differenceH;
                    vibration();
                    //矫正角度
                    mCorrectAngle = true;
                    mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                    mDownPoint.set(-1000, -1000);
                } else if (sizeHCorrect && Math.abs(mShowRect.height() - containerHeight) < CORRECT_ANGLE) {
                    float differenceH = (mShowRect.height() - containerHeight) / 2;
                    float differenceW = (mShowRect.width() - containerHeight * (mShowRect.width() / mShowRect.height())) / 2;
                    mShowRect.left = mShowRect.left + differenceW;
                    mShowRect.right = mShowRect.right - differenceW;
                    mShowRect.top = mShowRect.top + differenceH;
                    mShowRect.bottom = mShowRect.bottom - differenceH;
                    vibration();
                    //矫正角度
                    mCorrectAngle = true;
                    mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                    mDownPoint.set(-1000, -1000);
                }
            } else if (Math.abs(mAngle) == 90 || Math.abs(mAngle) == 270) {
                if (sizeWCorrect2 && Math.abs(mShowRect.width() - containerHeight) < CORRECT_ANGLE) {
                    float differenceW = (mShowRect.width() - containerHeight) / 2;
                    float differenceH = (mShowRect.height() - containerHeight
                            / (mShowRect.width() / mShowRect.height())) / 2;
                    mShowRect.left = mShowRect.left + differenceW;
                    mShowRect.right = mShowRect.right - differenceW;
                    mShowRect.top = mShowRect.top + differenceH;
                    mShowRect.bottom = mShowRect.bottom - differenceH;
                    vibration();
                    //矫正角度
                    mCorrectAngle = true;
                    mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                    mDownPoint.set(-1000, -1000);
                } else if (sizeHCorrect2 && Math.abs(mShowRect.height() - containerWidth) < CORRECT_ANGLE) {
                    float differenceH = (mShowRect.height() - containerWidth) / 2;
                    float differenceW = (mShowRect.width() - containerWidth * (mShowRect.width() / mShowRect.height())) / 2;
                    mShowRect.left = mShowRect.left + differenceW;
                    mShowRect.right = mShowRect.right - differenceW;
                    mShowRect.top = mShowRect.top + differenceH;
                    mShowRect.bottom = mShowRect.bottom - differenceH;
                    vibration();
                    //矫正角度
                    mCorrectAngle = true;
                    mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                    mDownPoint.set(-1000, -1000);
                }
            }
            mListener.onRectChange(mShowRect, mAngle);
        }
    }

    /**
     * 一个手指点击
     */
    private void touchOneDown(MotionEvent event) {
        centerPointF.set(mShowRect.centerX(), mShowRect.centerY());
        mDownPoint.set(event.getX(), event.getY());
        mTempAngle = mAngle;
        mTempShowRectF.set(mShowRect);
        mTwoPoint = false;
        mEnabledAngle = false;
        mClickDelete = isContains(mDeleteRectF, mDownPoint.x, mDownPoint.y, true);
        mClickControl = isContains(mControlRectF, mDownPoint.x, mDownPoint.y, true);
        mClickLt = false;
        mClickRt = false;
        mClickRb = false;
        mClickLb = false;
        if (mIsMorph) {
            if (mTempPointFList.size() < 4) {
                mTempPointFList.add(new PointF());
                mTempPointFList.add(new PointF());
                mTempPointFList.add(new PointF());
                mTempPointFList.add(new PointF());
            }
            for (int i = 0; i < 4; i++) {
                mTempPointFList.get(i).set(mShowPointFList.get(i));
            }
            if (mIsMorphEnabled) {
                //判断点击的哪一个控制区域
                mClickLt = isContains(mLtRectF, mDownPoint.x, mDownPoint.y, false);
                mClickRt = isContains(mRtRectF, mDownPoint.x, mDownPoint.y, false);
                mClickRb = isContains(mRbRectF, mDownPoint.x, mDownPoint.y, false);
                mClickLb = isContains(mLbRectF, mDownPoint.x, mDownPoint.y, false);
            }
            mConvertPoint.set(convertPoint(mDownPoint.x, mDownPoint.y));
        }
        invalidate();
    }

    /**
     * 一个手指移动
     */
    private void touchOneMove(MotionEvent event) {
        float containerWidth = mListener.getWidth();
        float containerHeight = mListener.getHeight();
        if (mIsMorph) {
            PointF p = convertPoint(event.getX(), event.getY());
            float moveX = p.x - mConvertPoint.x;
            float moveY = p.y - mConvertPoint.y;
            for (int i = 0; i < 4; i++) {
                PointF pointF = mTempPointFList.get(i);
                mShowPointFList.get(i).set(pointF.x + moveX, pointF.y + moveY);
            }
            if (mListener.onPointFChange(mShowPointFList, mAngle)) {
                invalidate();
            }
        } else {
            float moveX = event.getX() - mDownPoint.x;
            float moveY = event.getY() - mDownPoint.y;
            mShowRect.set(mTempShowRectF.left + moveX,
                    mTempShowRectF.top + moveY,
                    mTempShowRectF.right + moveX,
                    mTempShowRectF.bottom + moveY);

            //限制区域
            if (mLimitArea) {
                if (mShowRect.left > containerWidth - 1) {
                    float adjust = mShowRect.left - containerWidth + 1;
                    mShowRect.set(mShowRect.left - adjust, mShowRect.top,
                            mShowRect.right - adjust, mShowRect.bottom);
                } else if (mShowRect.right < 1) {
                    float adjust = mShowRect.right;
                    mShowRect.set(mShowRect.left - adjust, mShowRect.top,
                            mShowRect.right - adjust, mShowRect.bottom);
                } else if (mShowRect.top > containerHeight - 1) {
                    float adjust = mShowRect.top - containerHeight + 1;
                    mShowRect.set(mShowRect.left, mShowRect.top - adjust,
                            mShowRect.right, mShowRect.bottom - adjust);
                } else if (mShowRect.bottom < 1) {
                    float adjust = mShowRect.bottom;
                    mShowRect.set(mShowRect.left, mShowRect.top - adjust,
                            mShowRect.right, mShowRect.bottom - adjust);
                }
            }
            if (mListener.onRectChange(mShowRect, mAngle)) {
                invalidate();
            }
        }
    }

    /**
     * 点控制
     */
    private void touchOnePointFControl(MotionEvent event) {
        PointF p = convertPoint(event.getX(), event.getY());
        float moveX = p.x - mConvertPoint.x;
        float moveY = p.y - mConvertPoint.y;
        if (mClickLt) {
            PointF pointF = mTempPointFList.get(0);
            mShowPointFList.get(0).set(pointF.x + moveX, pointF.y + moveY);
        } else if (mClickRt) {
            PointF pointF = mTempPointFList.get(1);
            mShowPointFList.get(1).set(pointF.x + moveX, pointF.y + moveY);
        } else if (mClickRb) {
            PointF pointF = mTempPointFList.get(2);
            mShowPointFList.get(2).set(pointF.x + moveX, pointF.y + moveY);
        } else if (mClickLb) {
            PointF pointF = mTempPointFList.get(3);
            mShowPointFList.get(3).set(pointF.x + moveX, pointF.y + moveY);
        }
        if (mListener.onPointFChange(mShowPointFList, mAngle)) {
            invalidate();
        }
    }

    /**
     * 一个手指控制
     */
    private void touchOneControl(MotionEvent event) {
        float containerWidth = mListener.getWidth();
        float containerHeight = mListener.getHeight();
        // 计算手指在屏幕上滑动的距离比例
        double temp = Math.pow(mDownPoint.x - centerPointF.x, 2) + Math.pow(mDownPoint.y - centerPointF.y, 2);
        //上一次的点到中心点的距离
        double preLength = Math.sqrt(temp);

        double temp2 = Math.pow(event.getX() - centerPointF.x, 2) + Math.pow(event.getY() - centerPointF.y, 2);
        //新的点到中心点的距离
        double length = Math.sqrt(temp2);
        //当前与上次的缩放比
        float scale = (float) (length / preLength);
        if (mCorrectAngle) {
            if (scale < 0.7 || scale > 1.3) {
                mHandler.removeMessages(MSG_ANGLE);
                mCorrectAngle = false;
                mScale = scale;
            } else {
                mScale = 1;
            }
        } else {
            mScale = scale;
        }
        //锁定大小
        if (mLockSize) {
            mScale = 1;
        }
        // 计算手指滑动的角度
        float radian = (float) (Math.atan2(event.getY() - centerPointF.y, event.getX() - centerPointF.x) - Math.atan2(mDownPoint.y - centerPointF.y, mDownPoint.x - centerPointF.x));
        // 弧度转换为角度
        float diffAngle = (float) (radian * 180 / Math.PI);
        float angle = mTempAngle + diffAngle;
        //锁定角度
        if (mLockAngle) {
            angle = mTempAngle;
        } else {
            //如果角度 相差5  是90整数倍
            if (!mCorrectAngle && Math.abs(mAngle % CORRECT_ANGLE)
                    >= ANGLE_DOWN && Math.abs(mAngle % CORRECT_ANGLE)
                    <= ANGLE_UP && (Math.abs(angle % CORRECT_ANGLE)
                    < ANGLE_DOWN || Math.abs(angle % CORRECT_ANGLE)
                    > ANGLE_UP)) {
                int newAngle = (int) angle;
                if (newAngle > 0) {
                    if (newAngle % CORRECT_ANGLE < ANGLE_DOWN) {
                        newAngle = newAngle / CORRECT_ANGLE * CORRECT_ANGLE;
                    } else if (newAngle % CORRECT_ANGLE > ANGLE_UP) {
                        newAngle = newAngle / CORRECT_ANGLE * CORRECT_ANGLE + CORRECT_ANGLE;
                    }
                } else {
                    if (newAngle % CORRECT_ANGLE > -ANGLE_DOWN) {
                        newAngle = newAngle / CORRECT_ANGLE * CORRECT_ANGLE;
                    } else if (newAngle % CORRECT_ANGLE < -ANGLE_UP) {
                        newAngle = newAngle / CORRECT_ANGLE * CORRECT_ANGLE - CORRECT_ANGLE;
                    }
                }
                //触发震动
                vibration();
                //矫正角度
                mCorrectAngle = true;
                mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                //最终角度和大小
                mAngle = newAngle % 360;
                mMatrix.reset();
                mMatrix.postScale(mScale, mScale, mTempShowRectF.centerX(), mTempShowRectF.centerY());
                mMatrix.mapRect(mShowRect, mTempShowRectF);
                if (mListener.onRectChange(mShowRect, mAngle)) {
                    invalidate();
                }
            }
        }
        if (!mCorrectAngle) {
            //最终角度和大小
            boolean sizeWCorrect = Math.abs(mShowRect.width() - containerWidth) > CORRECT_ANGLE;
            boolean sizeHCorrect = Math.abs(mShowRect.height() - containerHeight) > CORRECT_ANGLE;
            boolean sizeWCorrect2 = Math.abs(mShowRect.width() - containerHeight) > CORRECT_ANGLE;
            boolean sizeHCorrect2 = Math.abs(mShowRect.height() - containerWidth) > CORRECT_ANGLE;
            mAngle = angle % 360;
            mMatrix.reset();
            mMatrix.postScale(mScale, mScale, mTempShowRectF.centerX(), mTempShowRectF.centerY());
            mMatrix.mapRect(mShowRect, mTempShowRectF);
            //限制缩放范围
            float asp = mShowRect.width() / mShowRect.height();
            if (mShowRect.width() < MIN_SCALE * containerWidth) {
                //缩小到最小
                float width = MIN_SCALE * containerWidth;
                mShowRect.set(mShowRect.centerX() - width / 2,
                        mShowRect.centerY() - width / asp / 2,
                        mShowRect.centerX() + width / 2,
                        mShowRect.centerY() + width / asp / 2);
            } else if (mShowRect.height() < MIN_SCALE * containerHeight) {
                float height = MIN_SCALE * containerHeight;
                mShowRect.set(mShowRect.centerX() - height * asp / 2,
                        mShowRect.centerY() - height / 2,
                        mShowRect.centerX() + height * asp / 2,
                        mShowRect.centerY() + height / 2);
            } else if (mShowRect.width() > MAX_SCALE * containerWidth) {
                float width = MAX_SCALE * containerWidth;
                mShowRect.set(mShowRect.centerX() - width / 2,
                        mShowRect.centerY() - width / asp / 2,
                        mShowRect.centerX() + width / 2,
                        mShowRect.centerY() + width / asp / 2);
            } else if (mShowRect.height() > MAX_SCALE * containerHeight) {
                float height = MAX_SCALE * containerHeight;
                mShowRect.set(mShowRect.centerX() - height * asp / 2,
                        mShowRect.centerY() - height / 2,
                        mShowRect.centerX() + height * asp / 2,
                        mShowRect.centerY() + height / 2);
            }
            //矫正宽高
            if (Math.abs(mAngle) == 0 || Math.abs(mAngle) == 180) {
                if (sizeWCorrect && Math.abs(mShowRect.width() - containerWidth) < CORRECT_ANGLE) {
                    float differenceW = (mShowRect.width() - containerWidth) / 2;
                    float differenceH = (mShowRect.height() - containerWidth
                            / (mShowRect.width() / mShowRect.height())) / 2;
                    mShowRect.left = mShowRect.left + differenceW;
                    mShowRect.right = mShowRect.right - differenceW;
                    mShowRect.top = mShowRect.top + differenceH;
                    mShowRect.bottom = mShowRect.bottom - differenceH;
                    vibration();
                    //矫正角度
                    mCorrectAngle = true;
                    mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                } else if (sizeHCorrect && Math.abs(mShowRect.height() - containerHeight) < CORRECT_ANGLE) {
                    float differenceH = (mShowRect.height() - containerHeight) / 2;
                    float differenceW = (mShowRect.width() - containerHeight * (mShowRect.width() / mShowRect.height())) / 2;
                    mShowRect.left = mShowRect.left + differenceW;
                    mShowRect.right = mShowRect.right - differenceW;
                    mShowRect.top = mShowRect.top + differenceH;
                    mShowRect.bottom = mShowRect.bottom - differenceH;
                    vibration();
                    //矫正角度
                    mCorrectAngle = true;
                    mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                }
            } else if (Math.abs(mAngle) == 90 || Math.abs(mAngle) == 270) {
                if (sizeWCorrect2 && Math.abs(mShowRect.width() - containerHeight) < CORRECT_ANGLE) {
                    float differenceW = (mShowRect.width() - containerHeight) / 2;
                    float differenceH = (mShowRect.height() - containerHeight
                            / (mShowRect.width() / mShowRect.height())) / 2;
                    mShowRect.left = mShowRect.left + differenceW;
                    mShowRect.right = mShowRect.right - differenceW;
                    mShowRect.top = mShowRect.top + differenceH;
                    mShowRect.bottom = mShowRect.bottom - differenceH;
                    vibration();
                    //矫正角度
                    mCorrectAngle = true;
                    mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                } else if (sizeHCorrect2 && Math.abs(mShowRect.height() - containerWidth) < CORRECT_ANGLE) {
                    float differenceH = (mShowRect.height() - containerWidth) / 2;
                    float differenceW = (mShowRect.width() - containerWidth * (mShowRect.width() / mShowRect.height())) / 2;
                    mShowRect.left = mShowRect.left + differenceW;
                    mShowRect.right = mShowRect.right - differenceW;
                    mShowRect.top = mShowRect.top + differenceH;
                    mShowRect.bottom = mShowRect.bottom - differenceH;
                    vibration();
                    //矫正角度
                    mCorrectAngle = true;
                    mHandler.sendEmptyMessageDelayed(MSG_ANGLE, 500);
                }
            }
            if (mListener.onRectChange(mShowRect, mAngle)) {
                invalidate();
            }
        }
    }


    /**
     * 是否控制按钮
     */
    private boolean isContains(RectF rectF, float x, float y, boolean angle) {
        //x y 旋转角度
        float[] down = new float[]{x, y};
        mMatrix.reset();
        mMatrix.postTranslate(-mTranX, -mTranY);
        if (angle) {
            mMatrix.postRotate(-mAngle, mListener.getWidth() / 2.0f, mListener.getHeight() / 2.0f);
        }
        mMatrix.mapPoints(down, down);
        int value = 20;
        return down[0] >= rectF.left - value && down[0] < rectF.right + value
                && down[1] >= rectF.top - value && down[1] < rectF.bottom + value;
    }

    /**
     * 转换点
     */
    private PointF convertPoint(float dstX, float dstY) {
        //x y 旋转角度
        float[] down = new float[]{dstX, dstY};
        mMatrix.reset();
        mMatrix.postTranslate(-mTranX, -mTranY);
        mMatrix.mapPoints(down, down);
        return new PointF(down[0], down[1]);
    }

    /**
     * 振动
     */
    private void vibration() {
        //触发震动
        Vibrator vibrator = (Vibrator) mContext.getSystemService(Activity.VIBRATOR_SERVICE);
        if (vibrator == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vibrator.vibrate(40);
        }
    }

    private static final int MSG_ANGLE = 22;

    private final Handler mHandler = new Handler(message -> {
        if (message.what == MSG_ANGLE) {
            mCorrectAngle = false;
        }
        return false;
    });

    /**
     * 计算两点之间的距离 缩放
     */
    private double getDistance(MotionEvent event) {
        return Utils.getDistance(event, mStartLen);
    }

    /**
     * 用于计算两个两个手指之间形成的直线与x轴的夹角
     *
     * @return 夹角
     */
    private int getDeg(MotionEvent event) {
        int pointerCount = event.getPointerCount();
        int pointerId = event.getPointerId(0);
        int pointerId1 = event.getPointerId(1);
        if (pointerId > pointerCount || pointerId1 > pointerCount) {
            return 0;
        }
        try {
            Point point1 = new Point((int) event.getX(pointerId), (int) event.getY(pointerId));
            Point point2 = new Point((int) event.getX(pointerId1), (int) event.getY(pointerId1));
            float x = point2.x - point1.x;
            float y = point2.y - point1.y;
            return (int) (Math.atan2(y, x) * 180 / Math.PI);
        } catch (IllegalArgumentException e) {
            e.printStackTrace();
        }
        return 0;
    }

    /**
     * 获取两条直线相交的点
     */
    public PointF getIntersectPoint(PointF p1, PointF p2, PointF p3, PointF p4, boolean next) {
        if (null == p1 || null == p2 || null == p3 || null == p4) {
            return null;
        }
        double A1 = p1.y - p2.y;
        double B1 = p2.x - p1.x;
        double C1 = A1 * p1.x + B1 * p1.y;

        double A2 = p3.y - p4.y;
        double B2 = p4.x - p3.x;
        double C2 = A2 * p3.x + B2 * p3.y;

        double det_k = A1 * B2 - A2 * B1;

        if (Math.abs(det_k) < 0.00001f) {
            return null;
        }
        double a = B2 / det_k;
        double b = -1 * B1 / det_k;
        double c = -1 * A2 / det_k;
        double d = A1 / det_k;

        double x = a * C1 + b * C2;
        double y = c * C1 + d * C2;

        float minX = Math.min(p1.x, Math.min(p2.x, Math.min(p3.x, p4.x)));
        float maxX = Math.max(p1.x, Math.max(p2.x, Math.max(p3.x, p4.x)));
        float minY = Math.min(p1.y, Math.min(p2.y, Math.min(p3.y, p4.y)));
        float maxY = Math.max(p1.y, Math.max(p2.y, Math.max(p3.y, p4.y)));
        if (x < minX || x > maxX || y < minY || y > maxY) {
            if (next) {
                return getIntersectPoint(p1, p3, p2, p4, false);
            } else {
                return null;
            }
        }
        return new PointF((float) x, (float) y);
    }

    private OnDragListener mListener;

    public void setListener(OnDragListener listener) {
        mListener = listener;
    }

    /**
     * 位置改变
     */
    public interface OnDragListener {

        /**
         * 改变   现在显示区域、旋转角度、
         */
        boolean onRectChange(RectF rectF, float angle);

        /**
         * 变化
         */
        boolean onPointFChange(ArrayList<PointF> pointList, float angle);

        /**
         * 抬起
         */
        void onTouchUp();

        /**
         * down
         */
        void onDown();

        /**
         * 获取宽度
         */
        float getWidth();

        /**
         * 获取高度
         */
        float getHeight();

        /**
         * 点击
         */
        void onClick(float x, float y);

        /**
         * 删除
         */
        void onDelete();

    }

    public void recycler() {
        mHandler.removeCallbacksAndMessages(null);
    }

    /**
     * 手势
     */
    public class MyGestureDetector extends GestureDetector.SimpleOnGestureListener {

        //单击确认，即很快的按下并抬起，但并不连续点击第二下
        @Override
        public boolean onSingleTapConfirmed(MotionEvent event) {
            if (mShowRect.contains(event.getX(), event.getY())) {
                //点击在当前区域
                mListener.onClick(-1, -1);
            } else {
                //未在区域内
                mListener.onClick(event.getX(), event.getY());
            }
            return true;
        }

    }


}
