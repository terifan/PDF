# PDF

A Java library for generating PDF documents. It provides page-level drawing
and layout primitives for text, tables, images, and a subset of SVG.

## Features

- PDF 1.6 output, with optional content compression and configurable page sizes.
- Styled paragraphs, text wrapping, alignment, and positioned text areas.
- Standard PDF fonts and embedded TrueType fonts.
- Tables with headers, borders, and content that can continue across areas.
- JPEG and PNG images, and vector content from supported SVG files.

SVG support is limited to paths and groups, selected fills and fill rules,
viewBox, and the `M/L/H/V/C/S/Q/T/Z` path commands. Unsupported SVG features
are rejected.

## Requirements and build

- JDK 25 (the version configured by the project)
- Apache Ant, or NetBeans with Ant support

From the repository root, build the JAR with:

```sh
ant jar
```

The output is `dist/PDF.jar`. Add it to your application's classpath. The
project's library source has no external dependencies configured; the tests
use TestNG, which must be supplied separately through the NetBeans library
configuration.

## Quick start

This example loads a TrueType font and writes a single A4 page:

```java
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.terifan.pdfwriter.ExtendedFont;
import org.terifan.pdfwriter.Font;
import org.terifan.pdfwriter.PDFWriter;
import org.terifan.pdfwriter.Page;
import org.terifan.pdfwriter.Paragraph;
import org.terifan.pdfwriter.Style;
import org.terifan.pdfwriter.TextArea;

public class HelloPdf {
    public static void main(String[] args) throws Exception {
        Font font = new ExtendedFont(Files.readAllBytes(Path.of("font.ttf")));
        Style style = new Style(font, 18);

        try (PDFWriter pdf = new PDFWriter(new FileOutputStream("hello.pdf"));
             Page page = pdf.addPage()) {
            Paragraph text = new Paragraph(style, "Hello, PDF!");
            page.append(new TextArea(50, 790, 545, 700, text));
        }
    }
}
```

Replace `font.ttf` with the path to a TrueType font you are entitled to use.
`TextArea` bounds are specified as left, top, right, and bottom in PDF points,
with the origin at the bottom left of the page. The default first page is A4
portrait; use `pdf.addPage(dimension)` for a different size. Close the page
and writer to finish the document.

## Examples

The [`src/samples`](src/samples) directory contains examples of
[paragraph layout](src/samples/TestParagraphLayout.java),
[fonts and images](src/samples/TestMultipleFonts.java),
[tables](src/samples/TestTable.java),
[SVG](src/samples/TestSVG.java), and
[anchored text](src/samples/TestSingleCenter.java). Several examples write to
`c:\temp\output.pdf`; change the output path before running them.

## License

The project is released under the [Unlicense](LICENSE). Sample assets may
have their own terms; check their provenance and permissions before reuse.
