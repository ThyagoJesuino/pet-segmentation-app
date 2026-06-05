package com.example.petsegmentationapp;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.exifinterface.media.ExifInterface;
import org.tensorflow.lite.Interpreter;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;

public class MainActivity extends AppCompatActivity {

    private ImageView imageViewOriginal;
    private ImageView imageViewMask;
    private TextView textViewInfo;
    private Button buttonSelectImage;
    private Button buttonSegment;

    private Bitmap originalBitmap;
    private Interpreter tfliteInterpreter;

    private final int INPUT_SIZE = 128;
    private final int NUM_CLASSES = 3;

    private final ActivityResultLauncher<Intent> galleryLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri selectedImageUri = result.getData().getData();
                    if (selectedImageUri != null) {
                        try {
                            originalBitmap = getCorrectlyOrientedBitmap(selectedImageUri);
                            originalBitmap = Bitmap.createScaledBitmap(originalBitmap, INPUT_SIZE, INPUT_SIZE, true);
                            imageViewOriginal.setImageBitmap(originalBitmap);
                            textViewInfo.setText("✅ Imagem carregada! Clique em Segmentar");
                            textViewInfo.setTextColor(Color.parseColor("#2196F3"));
                            imageViewMask.setImageBitmap(null);
                        } catch (Exception e) {
                            textViewInfo.setText("❌ Erro: " + e.getMessage());
                        }
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        imageViewOriginal = findViewById(R.id.imageViewOriginal);
        imageViewMask = findViewById(R.id.imageViewMask);
        textViewInfo = findViewById(R.id.textViewInfo);
        buttonSelectImage = findViewById(R.id.buttonSelectImage);
        buttonSegment = findViewById(R.id.buttonSegment);

        loadModel();

        buttonSelectImage.setOnClickListener(v -> openGallery());
        buttonSegment.setOnClickListener(v -> runSegmentation());
    }

    private void loadModel() {
        try {
            tfliteInterpreter = new Interpreter(loadModelFile());
            textViewInfo.setText("✅ Modelo TFLite carregado (FP32)");
            textViewInfo.setTextColor(Color.parseColor("#4CAF50"));
        } catch (Exception e) {
            textViewInfo.setText("❌ Erro ao carregar modelo: " + e.getMessage());
            textViewInfo.setTextColor(Color.parseColor("#F44336"));
        }
    }

    private MappedByteBuffer loadModelFile() throws IOException {
        return new FileInputStream(getAssets().openFd("unet_segmentation.tflite").getFileDescriptor())
                .getChannel()
                .map(FileChannel.MapMode.READ_ONLY,
                        getAssets().openFd("unet_segmentation.tflite").getStartOffset(),
                        getAssets().openFd("unet_segmentation.tflite").getDeclaredLength());
    }

    private Bitmap getCorrectlyOrientedBitmap(Uri uri) throws IOException {
        InputStream inputStream = getContentResolver().openInputStream(uri);
        Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
        if (inputStream != null) inputStream.close();

        InputStream exifStream = getContentResolver().openInputStream(uri);
        ExifInterface exif = new ExifInterface(exifStream);
        int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        if (exifStream != null) exifStream.close();

        Matrix matrix = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                matrix.postRotate(90);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                matrix.postRotate(180);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                matrix.postRotate(270);
                break;
        }

        return matrix.isIdentity() ? bitmap :
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryLauncher.launch(intent);
    }

    private void runSegmentation() {
        if (originalBitmap == null) {
            textViewInfo.setText("⚠️ Selecione uma imagem primeiro!");
            textViewInfo.setTextColor(Color.parseColor("#FF9800"));
            return;
        }

        if (tfliteInterpreter == null) {
            textViewInfo.setText("❌ Modelo não carregado!");
            textViewInfo.setTextColor(Color.parseColor("#F44336"));
            return;
        }

        textViewInfo.setText("🔮 Processando segmentação...");
        textViewInfo.setTextColor(Color.parseColor("#9C27B0"));

        try {
            ByteBuffer inputBuffer = bitmapToByteBuffer(originalBitmap);
            float[][][][] outputBuffer = new float[1][INPUT_SIZE][INPUT_SIZE][NUM_CLASSES];

            long startTime = System.currentTimeMillis();
            tfliteInterpreter.run(inputBuffer, outputBuffer);
            long inferenceTime = System.currentTimeMillis() - startTime;

            Bitmap resultBitmap = originalBitmap.copy(Bitmap.Config.ARGB_8888, true);
            Canvas canvas = new Canvas(resultBitmap);
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setStyle(android.graphics.Paint.Style.FILL);

            for (int i = 0; i < INPUT_SIZE; i++) {
                for (int j = 0; j < INPUT_SIZE; j++) {
                    int maxClass = 0;
                    float maxValue = outputBuffer[0][i][j][0];
                    for (int c = 1; c < NUM_CLASSES; c++) {
                        if (outputBuffer[0][i][j][c] > maxValue) {
                            maxValue = outputBuffer[0][i][j][c];
                            maxClass = c;
                        }
                    }

                    if (maxClass == 1) {
                        paint.setColor(Color.argb(180, 255, 100, 100));
                        canvas.drawPoint(j, i, paint);
                    } else if (maxClass == 2) {
                        paint.setColor(Color.argb(180, 100, 255, 100));
                        canvas.drawPoint(j, i, paint);
                    }
                }
            }

            imageViewMask.setImageBitmap(resultBitmap);
            textViewInfo.setText("✅ Segmentação concluída! (" + inferenceTime + "ms - FP32)");
            textViewInfo.setTextColor(Color.parseColor("#4CAF50"));

        } catch (Exception e) {
            textViewInfo.setText("❌ Erro: " + e.getMessage());
            textViewInfo.setTextColor(Color.parseColor("#F44336"));
        }
    }

    private ByteBuffer bitmapToByteBuffer(Bitmap bitmap) {
        Bitmap resizedBitmap = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);
        ByteBuffer buffer = ByteBuffer.allocateDirect(1 * INPUT_SIZE * INPUT_SIZE * 3 * 4);
        buffer.order(ByteOrder.nativeOrder());

        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        resizedBitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);

        for (int pixel : pixels) {
            float r = ((pixel >> 16) & 0xFF) / 255.0f;
            float g = ((pixel >> 8) & 0xFF) / 255.0f;
            float b = (pixel & 0xFF) / 255.0f;
            buffer.putFloat(r);
            buffer.putFloat(g);
            buffer.putFloat(b);
        }

        return buffer;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (tfliteInterpreter != null) {
            tfliteInterpreter.close();
        }
    }
}