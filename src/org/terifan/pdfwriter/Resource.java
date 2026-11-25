package org.terifan.pdfwriter;

import java.io.IOException;


public abstract class Resource
{
	private final KEY mKey;
	private String mIdentity;


	Resource()
	{
		mKey = new KEY();
	}


	KEY getKEY()
	{
		return mKey;
	}


	void setIdentity(String aIdentity)
	{
		mIdentity = aIdentity;
	}


	public String getIdentity()
	{
		return mIdentity;
	}


	abstract Ref print(PDFWriter aWriter) throws IOException;
}
