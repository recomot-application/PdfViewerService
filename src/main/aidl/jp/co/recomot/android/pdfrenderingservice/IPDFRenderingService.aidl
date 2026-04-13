/*
 * IPDFRenderingService.aidl
 *
 * This file is public domain.
 * No rights reserved.
 */

package jp.co.recomot.android.pdfrenderingservice;

interface IPDFRenderingService {
	int open(in byte[] pdfData);
	void close();

	int countPages();
	float[] getPageSize(int page);

	byte[] drawPage(int page, int pageW, int pageH,
			int patchX, int patchY, int patchW, int patchH);
	byte[] getBitmapData(int blockIndex);

	boolean authenticatePassword(in String password);

	int openPostedData();
	void postPdfData(in byte[] pdfDataBlock);
}