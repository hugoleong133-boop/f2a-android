package local.f2a.totp;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.Result;

/** 摄像头预览 + ZXing 解码（用已废弃但零依赖的 android.hardware.Camera API）。 */
public class ScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {
    private SurfaceView surfaceView;
    private SurfaceHolder holder;
    private Camera camera;
    private boolean decoded = false;
    private int previewW = 640;
    private int previewH = 480;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        surfaceView = new SurfaceView(this);
        root.addView(surfaceView);

        TextView hint = new TextView(this);
        hint.setText("对准 2FA 二维码");
        hint.setTextSize(16);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = 80;
        root.addView(hint, lp);

        setContentView(root);
        surfaceView.getHolder().addCallback(this);
    }

    @Override
    public void surfaceCreated(SurfaceHolder h) {
        holder = h;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
            return;
        }
        openCamera(h);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == 1 && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            openCamera(holder);
        } else {
            finish();
        }
    }

    private void openCamera(SurfaceHolder h) {
        try {
            camera = Camera.open();
            Camera.Parameters p = camera.getParameters();
            Camera.Size s = p.getPreviewSize();
            previewW = s.width;
            previewH = s.height;
            camera.setPreviewDisplay(h);
            camera.setPreviewCallback(this);
            camera.startPreview();
        } catch (Exception e) {
            finish();
        }
    }

    @Override
    public void onPreviewFrame(byte[] data, Camera cam) {
        if (decoded) return;
        try {
            PlanarYUVLuminanceSource source = new PlanarYUVLuminanceSource(
                    data, previewW, previewH, 0, 0, previewW, previewH, false);
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
            Result result = new MultiFormatReader().decode(bitmap);
            if (result != null && result.getText() != null) {
                decoded = true;
                Intent out = new Intent();
                out.putExtra("result", result.getText());
                setResult(RESULT_OK, out);
                finish();
            }
        } catch (Exception e) {
            // NotFoundException：继续扫
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder h, int format, int w, int hh) {}

    @Override
    public void surfaceDestroyed(SurfaceHolder h) { releaseCamera(); }

    @Override
    protected void onPause() {
        super.onPause();
        releaseCamera();
    }

    private void releaseCamera() {
        if (camera != null) {
            try {
                camera.setPreviewCallback(null);
                camera.stopPreview();
                camera.release();
            } catch (Exception e) {}
            camera = null;
        }
    }
}
