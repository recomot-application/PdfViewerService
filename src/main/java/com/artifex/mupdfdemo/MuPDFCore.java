package com.artifex.mupdfdemo;

import android.graphics.Bitmap;
import android.util.Log;

import com.artifex.mupdf.fitz.*;
import com.artifex.mupdf.fitz.android.AndroidDrawDevice;

public class MuPDFCore {
	private static final int DEFAULT_DPI = 160;
	private static final float POINTS_PER_INCH = 72f;
	private static final String TAG = "MuPDFCore";

	private Document document;
	private int numPages = -1;
	private String fileFormat;
	private int resolution = DEFAULT_DPI;
	private DisplayList displayList;
	private Page currentPage;
	private int currentPageNum = -1;

	public MuPDFCore(byte[] buffer) throws Exception {
		document = Document.openDocument(buffer, "pdf");
		if (document == null) throw new Exception("Failed to open document");
		numPages = document.countPages();
		fileFormat = null;
		try {
			fileFormat = document.getMetaData("format");
		} catch (Exception e) {
			Log.w(TAG, "Failed to get document format metadata", e);
		}
	}

	public int countPages() {
		return numPages;
	}

	public String getFileFormat() {
		return fileFormat;
	}

	public synchronized float[] getPageSize(int pageNum) {
		if (pageNum == currentPageNum && currentPage != null) {
			Rect bbox = currentPage.getBounds();
			return new float[] { bbox.x1 - bbox.x0, bbox.y1 - bbox.y0 };
		}

		Page page = null;
		try {
			page = document.loadPage(pageNum);
			Rect bbox = page.getBounds();
			return new float[] { bbox.x1 - bbox.x0, bbox.y1 - bbox.y0 };
		} finally {
			if (page != null) page.destroy();
		}
	}

	public synchronized Bitmap drawPage(int pageNum, int pageW, int pageH, int patchX, int patchY, int patchW, int patchH) {
		if (pageNum != currentPageNum) {
			if (currentPage != null) currentPage.destroy();
			currentPage = document.loadPage(pageNum);
			if (displayList != null) displayList.destroy();
			displayList = null;
			currentPageNum = pageNum;
		}
		if (displayList == null && currentPage != null) {
			try {
				displayList = currentPage.toDisplayList();
			} catch (Exception ex) {
				Log.w(TAG, "Failed to create display list for page " + pageNum, ex);
				displayList = null;
			}
		}
		if (displayList == null || currentPage == null) {
			return null;
		}

		Bitmap bitmap = Bitmap.createBitmap(patchW, patchH, Bitmap.Config.ARGB_8888);

		drawPageInternal(bitmap, pageNum, pageW, pageH, patchX, patchY, patchW, patchH);

		return bitmap;
	}

	private synchronized void drawPageInternal(Bitmap bm, int pageNum, int pageW, int pageH, int patchX, int patchY, int patchW, int patchH) {
		float zoom = resolution / POINTS_PER_INCH;
		Matrix ctm = new Matrix(zoom, zoom);
		RectI bbox = new RectI(currentPage.getBounds().transform(ctm));
		float xscale = (float)pageW / (float)(bbox.x1 - bbox.x0);
		float yscale = (float)pageH / (float)(bbox.y1 - bbox.y0);
		ctm.scale(xscale, yscale);

		AndroidDrawDevice dev = new AndroidDrawDevice(bm, patchX, patchY);
		try {
			displayList.run(dev, ctm, new Cookie());
			dev.close();
		} finally {
			dev.destroy();
		}
	}

	public boolean needsPassword() {
		return document.needsPassword();
	}

	public boolean authenticatePassword(String password) {
		return document.authenticatePassword(password);
	}

	public void onDestroy() {
		if (displayList != null) {
			displayList.destroy();
			displayList = null;
		}
		if (currentPage != null) {
			currentPage.destroy();
			currentPage = null;
		}
		if (document != null) {
			document.destroy();
			document = null;
		}
	}
}