package jp.co.recomot.android.pdfrenderingservice;

import java.io.ByteArrayOutputStream;

import jp.co.recomot.android.pdfrenderingservice.IPDFRenderingService;

import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Bitmap.Config;
import android.os.IBinder;
import android.os.RemoteException;

import com.artifex.mupdfdemo.MuPDFCore;

public class PDFRenderingService extends Service {

	private static final int OPEN_RESULT_NG = -1;
	private static final int OPEN_RESULT_NEEDS_PASSWORD = -2;

	private static final int BITMAP_DATA_BLOCK_SIZE = 256000;

	private MuPDFCore mCore = null;
	private byte[] mBitmapData = null;
	private ByteArrayOutputStream mPdfData = null;

	@Override
	public void onCreate() {
	}

	@Override
	public void onDestroy() {
		if (mCore != null) {
			mCore.onDestroy();
			mCore = null;
		}

		mBitmapData = null;
		mPdfData = null;
	}

	@Override
	public IBinder onBind(Intent intent) {
		if (IPDFRenderingService.class.getName().equals(intent.getAction())) {
			return mBinder;
		}

		return null;
	}

	private final IPDFRenderingService.Stub mBinder = new IPDFRenderingService.Stub() {

		@Deprecated
		@Override
		public int open(byte[] pdfData) throws RemoteException {
			int result = OPEN_RESULT_NG;

			try {
				mCore = new MuPDFCore(pdfData);

				if (mCore == null) {
					result = OPEN_RESULT_NG;
				} else if (mCore.needsPassword()) {
					result = OPEN_RESULT_NEEDS_PASSWORD;
				} else {
					result = mCore.countPages();
				}
			} catch (Throwable e) {
			}

			return result;
		}

		@Override
		public int openPostedData() throws RemoteException {
			int result = OPEN_RESULT_NG;

			try {
				mCore = new MuPDFCore(mPdfData.toByteArray());

				if (mCore == null) {
					result = OPEN_RESULT_NG;
				} else if (mCore.needsPassword()) {
					result = OPEN_RESULT_NEEDS_PASSWORD;
				} else {
					result = mCore.countPages();
				}
			} catch (Throwable e) {
			} finally {
				mPdfData = null;
				System.gc();
			}

			return result;
		}

		@Override
		public void close() throws RemoteException {
			try {
				if (mCore != null) {
					mCore.onDestroy();
					mCore = null;
				}
			} catch (Throwable e) {
			} finally {
				mBitmapData = null;
				mPdfData = null;
				System.gc();
			}
		}

		@Override
		public void postPdfData(byte[] pdfDataBlock) throws RemoteException {
			try {
				if (mPdfData == null) {
					mPdfData = new ByteArrayOutputStream();
				}

				mPdfData.write(pdfDataBlock);
			} catch (Throwable e) {
			}
		}

		@Override
		public int countPages() throws RemoteException {
			int result = 0;

			try {
				if (mCore != null) {
					result =  mCore.countPages();
				}
			} catch (Throwable e) {
			}

			return result;
		}

		@Override
		public float[] getPageSize(int page) throws RemoteException {
			float[] result = null;

			try {
				if (mCore != null) {
					result = mCore.getPageSize(page);
				}
			} catch (Throwable e) {
			}

			return result;
		}

		@Override
		public byte[] drawPage(int page, int pageW, int pageH, int patchX,
				int patchY, int patchW, int patchH) throws RemoteException {
			byte[] result = null;

			Bitmap bitmapArgb8888 = null;
			Bitmap bitmapArgb4444 = null;

			try {
				if (mCore != null) {
					bitmapArgb8888 =
							mCore.drawPage(page, pageW, pageH,
									patchX, patchY, patchW, patchH);

					bitmapArgb4444 =
							bitmapArgb8888.copy(Config.ARGB_4444, false);

					ByteArrayOutputStream baos = new ByteArrayOutputStream();
					bitmapArgb4444.compress(Bitmap.CompressFormat.PNG, 100, baos);

					mBitmapData = baos.toByteArray();

					int dataBlockCount =
							calculateBitmapDataBlockCount(mBitmapData.length);

					ByteArrayOutputStream baosForResponse = new ByteArrayOutputStream();

					// 127 を超えることはない想定
					baosForResponse.write((byte) dataBlockCount);

					if (dataBlockCount > 1) {
						baosForResponse.write(mBitmapData, 0, BITMAP_DATA_BLOCK_SIZE);
					} else {
						baosForResponse.write(mBitmapData);
						mBitmapData = null;
					}

					result = baosForResponse.toByteArray();
				}
			} catch (Throwable e) {
			} finally {
				if (bitmapArgb8888 != null) bitmapArgb8888.recycle();
				if (bitmapArgb4444 != null) bitmapArgb4444.recycle();

				bitmapArgb8888 = null;
				bitmapArgb4444 = null;
				System.gc();
			}

			return result;
		}

		@Override
		public byte[] getBitmapData(int blockIndex) {
			if (mBitmapData == null) {
				return null;
			}

			int dataBlockCount = calculateBitmapDataBlockCount(mBitmapData.length);

			if (blockIndex >= dataBlockCount) {
				return null;
			}

			int offset = blockIndex * BITMAP_DATA_BLOCK_SIZE;
			int len = mBitmapData.length - offset;
			if (len > BITMAP_DATA_BLOCK_SIZE) {
				len = BITMAP_DATA_BLOCK_SIZE;
			}

			try {
				ByteArrayOutputStream bos = new ByteArrayOutputStream();
				bos.write(mBitmapData, offset, len);

				return bos.toByteArray();
			} catch (Throwable e) {
			} finally {
				if ((blockIndex + 1) == dataBlockCount) {
					mBitmapData = null;
				}
				System.gc();
			}

			return null;
		}

		private int calculateBitmapDataBlockCount(int dataSize) {
			int dataBlockCount;

			dataBlockCount = dataSize / BITMAP_DATA_BLOCK_SIZE;
			if (dataSize % BITMAP_DATA_BLOCK_SIZE > 0) {
				dataBlockCount++;
			}

			return dataBlockCount;
		}

		@Override
		public boolean authenticatePassword(String password)
				throws RemoteException {
			boolean result = false;

			try {
				if (mCore != null) {
					result = mCore.authenticatePassword(password);
				}
			} catch (Throwable e) {
			}

			return result;
		}

	};

}
