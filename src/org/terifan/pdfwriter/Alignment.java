package org.terifan.pdfwriter;


public enum Alignment
{
	LEFT,
	CENTER,
	RIGHT,
	/**
	 * Add space between words to fill the entire line.
	 */
	JUSTIFY,
	/**
	 * The first non-empty span is left aligned while all remaining spans are
	 * right aligned as a group within the available width. Useful for key/value text.
	 */
	SPLIT
}