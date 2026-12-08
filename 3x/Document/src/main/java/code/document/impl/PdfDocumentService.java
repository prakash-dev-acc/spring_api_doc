package code.document.impl;

import code.document.fw.ApiMeta;
import code.document.fw.EntityMeta;
import code.document.fw.FieldMeta;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates a professional API documentation PDF.
 * <p>
 * Design decisions:
 * - Cover page → TOC (multi-page if needed) → API Endpoints → Entity Models
 * - No Enum / DTO sections
 * - No "Group" field anywhere
 * - Example Request only shown when non-empty, placed AFTER all field sections
 * - GET / DELETE → no Request Body
 * - Fields rendered as a flat inline list (not a 6-column table):
 * name  (type)  [required]  — description
 * nested fields indented with └
 * - Entity fields rendered same way with full description
 * - Footer: doc title left | page number right
 * - TOC auto-paginates (no 1-page limit)
 */
public class PdfDocumentService
{

    // ── Page geometry ──────────────────────────────────────────────────────────
    private static final float PW = PDRectangle.A4.getWidth();   // 595
    private static final float PH = PDRectangle.A4.getHeight();  // 842
    private static final float ML = 45f;
    private static final float MR = 45f;
    private static final float MT = 52f;
    private static final float MB = 48f;  // bottom safe zone above footer
    private static final float CW = PW - ML - MR;  // ≈505
    private static final float FOOTER_Y = 28f;  // footer baseline from bottom
    private static final float LH = 13.5f;

    // ── Palette ────────────────────────────────────────────────────────────────
    private static final float[] C_NAVY = {0.10f, 0.18f, 0.35f};
    private static final float[] C_ACCENT = {0.18f, 0.42f, 0.76f};
    private static final float[] C_ALITE = {0.88f, 0.93f, 0.98f};
    private static final float[] C_WHITE = {1f, 1f, 1f};
    private static final float[] C_BLACK = {0f, 0f, 0f};
    private static final float[] C_DARK = {0.12f, 0.12f, 0.18f};
    private static final float[] C_GRAY = {0.48f, 0.48f, 0.52f};
    private static final float[] C_LGRAY = {0.82f, 0.82f, 0.85f};
    private static final float[] C_ROWALT = {0.96f, 0.96f, 0.98f};
    private static final float[] C_THBG = {0.20f, 0.28f, 0.42f};
    private static final float[] C_SBHEAD = {0.90f, 0.93f, 0.97f};  // sub-heading bg
    // Method colours
    private static final float[] C_GET = {0.10f, 0.54f, 0.20f};
    private static final float[] C_POST = {0.15f, 0.42f, 0.76f};
    private static final float[] C_PUT = {0.82f, 0.52f, 0.08f};
    private static final float[] C_PATCH = {0.52f, 0.12f, 0.62f};
    private static final float[] C_DELETE = {0.76f, 0.14f, 0.14f};
    private static final float[] C_OTHER = {0.38f, 0.38f, 0.38f};

    // Required badge
    private static final float[] C_REQ_BG = {0.95f, 0.22f, 0.22f};
    private static final float[] C_OPT_BG = {0.72f, 0.72f, 0.75f};

    // ── Document state ─────────────────────────────────────────────────────────
    private PDDocument doc;
    private PDPage curPage;
    private PDPageContentStream cs;
    private float yPos;
    private int pgNum;          // body page counter (1-based)
    private String footerTitle = "API Documentation";

    // ── Fonts ──────────────────────────────────────────────────────────────────
    private PDFont fR, fB, fI, fBI, fMono;

    // ── TOC entries: [reqCode, name, method, pageNum] ──────────────────────────
    private final List<String[]> toc = new ArrayList<>();

    // ── PDF cache — built once, reused on every subsequent call ───────────────
    private static volatile byte[] cachedPdf = null;
    private static final Object PDF_CACHE_LOCK = new Object();

    // ══════════════════════════════════════════════════════════════════════════
    //  ENTRY POINT
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Returns the API documentation PDF as a byte array.
     * The PDF is generated only once; subsequent calls return the cached copy.
     * Call {@link #invalidateCache()} to force a rebuild (e.g. after hot-reload).
     */
    public byte[] generateApiDocumentationPdf() throws IOException
    {
        if (cachedPdf != null) return cachedPdf;          // fast path (no lock)
        synchronized (PDF_CACHE_LOCK)
        {
            if (cachedPdf != null) return cachedPdf;      // double-checked locking
            cachedPdf = buildPdf();
        }
        return cachedPdf;
    }

    /**
     * Clears the cached PDF so the next call to {@link #generateApiDocumentationPdf()}
     * triggers a full rebuild. Call this after updating API metadata at runtime.
     */
    public static void invalidateCache()
    {
        synchronized (PDF_CACHE_LOCK)
        {
            cachedPdf = null;
        }
    }

    // ── Internal builder (called at most once unless cache is invalidated) ────

    private byte[] buildPdf() throws IOException
    {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        doc = new PDDocument();
        pgNum = 0;
        toc.clear();

        fR = new PDType1Font(FontName.HELVETICA);
        fB = new PDType1Font(FontName.HELVETICA_BOLD);
        fI = new PDType1Font(FontName.HELVETICA_OBLIQUE);
        fBI = new PDType1Font(FontName.HELVETICA_BOLD_OBLIQUE);
        fMono = new PDType1Font(FontName.COURIER);

        DocumentResource res = DocumentBuilder.getInstance().documentResource;
        String appName = san(res.getAppName());
        String appVersion = san(res.getAppVersion());
        footerTitle = appName.isEmpty() ? "API Documentation" : appName + "  —  API Documentation";

        // 1. Cover (physical page 0, no footer)
        buildCover(appName, appVersion);

        // 2. Reserve TOC pages — filled in after all content
        int tocStartIndex = doc.getNumberOfPages(); // will be physical index of first TOC page
        // Estimate how many TOC pages we'll need; we'll add them later.
        // Strategy: build all content first, collect toc[], then fill TOC pages.

        // 3. API Endpoints
        List<ApiMeta> apis = DocumentBuilder.getInstance().getApiMetaList();
        if (apis != null && !apis.isEmpty())
        {
            addChapter("API Endpoints");
            for (ApiMeta api : apis) renderApi(api);
        }

        // 4. Entity Models
        try
        {
            List<EntityMeta> entities = DocumentBuilder.getInstance().getEntityMetas();
            if (entities != null && !entities.isEmpty())
            {
                addChapter("Entity Models");
                for (EntityMeta e : entities) renderEntity(e);
            }
        } catch (Exception ignored)
        {
        }

        closePage();

        // 5. Insert TOC pages at position tocStartIndex
        insertTocPages(tocStartIndex);

        doc.save(baos);
        doc.close();
        return baos.toByteArray();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  COVER
    // ══════════════════════════════════════════════════════════════════════════

    private void buildCover(String appName, String appVersion) throws IOException
    {
        PDPage p = new PDPage(PDRectangle.A4);
        doc.addPage(p);
        PDPageContentStream s = new PDPageContentStream(doc, p);

        // Top navy band
        float bH = 280f;
        rect(s, 0, PH - bH, PW, bH, C_NAVY, true);
        rect(s, 0, PH - bH - 5, PW, 5, C_ACCENT, true);

        // App name + subtitle
        txt(s, san(appName, "Application"), fB, 30, C_WHITE, ML, PH - 100);
        txt(s, "API Reference Documentation", fR, 15, new float[]{0.78f, 0.86f, 0.96f}, ML, PH - 132);

        // Version / date below band
        txt(s, "Version  " + san(appVersion, "1.0"), fR, 11,
                new float[]{0.72f, 0.80f, 0.90f}, ML, PH - bH + 36);
        txt(s, "Generated  " + LocalDateTime.now()
                        .format(DateTimeFormatter.ofPattern("dd MMM yyyy   HH:mm")),
                fR, 11, new float[]{0.72f, 0.80f, 0.90f}, ML, PH - bH + 20);

        // Bottom stripe
        rect(s, 0, 0, PW, 6, C_ACCENT, true);

        s.close();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  TOC  — built after all content pages are known
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Inserts TOC pages into the document at position `insertAt` (0-based physical index).
     * PDFBox lets us reorder pages via doc.getPages().insertBefore / after, but the
     * simplest approach is to append them and then rotate in the page list.
     */
    private void insertTocPages(int insertAt) throws IOException
    {
        // How many rows fit per TOC page
        float startY = PH - MT - 68;  // below header
        float rowH = 16f;
        int rowsPerPage = (int) ((startY - MB) / rowH);
        int totalPages = (int) Math.ceil((double) toc.size() / rowsPerPage);
        if (totalPages == 0) totalPages = 1;

        List<PDPage> tocPages = new ArrayList<>();

        for (int tp = 0; tp < totalPages; tp++)
        {
            PDPage page = new PDPage(PDRectangle.A4);
            PDPageContentStream s = new PDPageContentStream(doc, page);

            // Header band
            rect(s, 0, PH - 62, PW, 62, C_NAVY, true);
            rect(s, 0, PH - 67, PW, 5, C_ACCENT, true);
            txt(s, "Table of Contents", fB, 20, C_WHITE, ML, PH - 40);
            if (totalPages > 1)
            {
                txt(s, "(" + (tp + 1) + " / " + totalPages + ")", fR, 10,
                        new float[]{0.70f, 0.78f, 0.90f}, PW - MR - 60, PH - 40);
            }

            float y = startY;

            // Column labels
            txt(s, "#", fB, 8, C_GRAY, ML, y);
            txt(s, "Request Code", fB, 8, C_GRAY, ML + 26, y);
            txt(s, "Name", fB, 8, C_GRAY, ML + 148, y);
            txt(s, "Method", fB, 8, C_GRAY, ML + 330, y);
            txt(s, "Page", fB, 8, C_GRAY, PW - MR - 30, y);

            // Accent line under labels
            line(s, ML, y - 3, PW - MR, y - 3, C_ACCENT, 0.8f);
            y -= rowH;

            int start = tp * rowsPerPage;
            int end = Math.min(start + rowsPerPage, toc.size());

            for (int i = start; i < end; i++)
            {
                String[] e = toc.get(i);
                float[] bg = (i % 2 == 0) ? C_WHITE : C_ROWALT;
                rect(s, ML, y - 3, CW, rowH - 1, bg, true);

                txt(s, String.valueOf(i + 1), fR, 8, C_GRAY, ML + 2, y + 3);
                txt(s, clip(e[0], fB, 8, 108), fB, 8, C_DARK, ML + 26, y + 3);
                txt(s, clip(e[1], fR, 8, 168), fR, 8, C_DARK, ML + 148, y + 3);

                // Method badge
                float[] mc = methodColor(e[2]);
                rect(s, ML + 330, y - 1, 40, 13, mc, true);
                String mLabel = e[2] == null ? "" : e[2].toUpperCase();
                txtCentered(s, mLabel, fB, 7, C_WHITE, ML + 330, 40, y + 4);

                txt(s, e[3], fB, 8, C_ACCENT, PW - MR - 28, y + 3);
                y -= rowH;
            }

            // Footer
            drawPageFooter(s, "Table of Contents", "—");
            s.close();
            tocPages.add(page);
        }

        // Insert TOC pages in correct order before the first content page.
        // Inserting in reverse (last page first, all before the same refPage)
        // means the first TOC page ends up at position insertAt, second at
        // insertAt+1, etc — which is exactly the right reading order.
        PDPage refPage = doc.getPage(insertAt);
        for (int i = tocPages.size() - 1; i >= 0; i--)
        {
            doc.getPages().insertBefore(tocPages.get(i), refPage);
            refPage = tocPages.get(i);   // next page inserts before this one → goes first
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  CHAPTER HEADING
    // ══════════════════════════════════════════════════════════════════════════

    private void addChapter(String title) throws IOException
    {
        if (cs != null) closePage();
        newPage();
        rect(ML, yPos - 2, CW, 3, C_ACCENT, true);
        yPos -= 10;
        setFill(C_NAVY);
        drawText(title, fB, 20, ML, yPos - 20);
        setFill(C_BLACK);
        yPos -= 32;
        hRule(C_LGRAY, 0.5f);
        yPos -= 10;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  API SECTION
    // ══════════════════════════════════════════════════════════════════════════

    private void renderApi(ApiMeta api) throws IOException
    {
        String reqCode = san(api.getReqCode(), "—");
        String name = san(api.getName(), "Unnamed");
        String method = san(api.getMethod(), "GET").toUpperCase();
        String url = san(api.getUrl());
        String desc = san(api.getDescription());
        String addInfo = san(api.getAdditionalInfo());
        String example = san(api.getExampleRequest());

        // Register TOC entry with CURRENT page number
        ensureSpace(90f);
        toc.add(new String[]{reqCode, name, method, String.valueOf(pgNum)});

        // ── Title bar ──────────────────────────────────────────────────────────
        float titleBarH = 26f;
        rect(ML, yPos - titleBarH, CW, titleBarH, C_ALITE, true);

        // Method badge
        float[] mc = methodColor(method);
        float badgeW = 50f;
        rect(ML, yPos - titleBarH, badgeW, titleBarH, mc, true);
        setFill(C_WHITE);
        drawTextCentered(method, fB, 10, ML, badgeW, yPos - 16);

        // ReqCode tag
        float tagX = ML + badgeW + 5;
        float tagW = textWidth(reqCode, fB, 9) + 12;
        rect(tagX, yPos - titleBarH + 3, tagW, titleBarH - 6, C_NAVY, true);
        setFill(C_WHITE);
        drawText(reqCode, fB, 9, tagX + 6, yPos - 16);

        // API name
        setFill(C_DARK);
        float nameX = tagX + tagW + 8;
        drawText(clip(name, fB, 13, CW - (nameX - ML) - 4), fB, 13, nameX, yPos - 16);
        setFill(C_BLACK);
        yPos -= titleBarH + 2;

        // ── URL line ───────────────────────────────────────────────────────────
        if (!url.isEmpty())
        {
            rect(ML, yPos - 16, CW, 18, new float[]{0.97f, 0.97f, 0.99f}, true);
            setFill(C_GRAY);
            drawText("URL", fB, 8, ML + 5, yPos - 10);
            setFill(C_ACCENT);
            drawText(clip(url, fR, 9, CW - 35), fR, 9, ML + 28, yPos - 10);
            setFill(C_BLACK);
            yPos -= 20;
        }

        // ── Description ────────────────────────────────────────────────────────
        if (!desc.isEmpty())
        {
            yPos -= 3;
            for (String line : wrap(desc, fR, 10, CW - 8))
            {
                ensureSpace(LH + 2);
                setFill(C_DARK);
                drawText(line, fR, 10, ML + 4, yPos);
                yPos -= LH;
            }
            yPos -= 3;
        }

        // ── Additional Info ────────────────────────────────────────────────────
        if (!addInfo.isEmpty())
        {
            yPos -= 2;
            for (String line : wrap(addInfo, fI, 9, CW - 8))
            {
                ensureSpace(LH);
                setFill(C_GRAY);
                drawText(line, fI, 9, ML + 4, yPos);
                yPos -= LH;
            }
            yPos -= 2;
        }

        yPos -= 4;

        // ── Field sections (no Request Body for GET/DELETE) ────────────────────
        boolean noBody = method.equals("GET") || method.equals("DELETE");

        renderFieldSection("Path Variables", api.getPathVariables(), false);
        renderFieldSection("Headers", api.getHeaders(), false);
        renderFieldSection("Query Parameters", api.getQueryParams(), true);
        if (!noBody)
        {
            renderFieldSection("Request Body", api.getRequestBody(), true);
        }
        renderFilterSection("Filter Parameters", api.getFilterInfos());
        renderStringListSection("Supported Filters", api.getSupportedFilters());

        // ── Example Request — AFTER all field sections, only if non-empty ──────
        if (!example.isEmpty() && !example.equals("{}") && !example.equals("[]"))
        {
            renderExampleBlock(example);
        }

        yPos -= 6;
        hRule(C_ALITE, 1f);
        yPos -= 14;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  FIELD SECTIONS  — flat inline list, not a table
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Renders fields as a clean list, one field per row:
     * [required badge]  fieldName  (Type)  —  description
     * Nested fields are indented.
     *
     * @param showExample if true, append  »  example  at end of line
     */
    private void renderFieldSection(String label, List<FieldMeta> fields, boolean showExample)
            throws IOException
    {
        if (fields == null || fields.isEmpty()) return;
        subHeading(label);
        renderFieldList(fields, 0, showExample);
        yPos -= 6;
    }

    private void renderFieldList(List<FieldMeta> fields, int depth, boolean showExample)
            throws IOException
    {
        if (fields == null) return;
        for (FieldMeta f : fields)
        {
            renderFieldRow(f, depth, showExample);
            // Recurse into nested fields
            if (f.getInnerFieldMeta() != null && !f.getInnerFieldMeta().isEmpty())
            {
                renderFieldList(f.getInnerFieldMeta(), depth + 1, showExample);
            }
        }
    }

    private void renderFieldRow(FieldMeta f, int depth, boolean showExample)
            throws IOException
    {
        ensureSpace(LH + 4);

        float indent = ML + 6 + depth * 14f;
        float maxLineW = CW - (indent - ML) - 4;
        float rowH = LH + 3;

        // Alternating row background (light tint)
        // We track row index via yPos parity — simpler: just use a subtle bg on hover
        // For PDF, do a very subtle stripe per row:
        rect(ML, yPos - rowH + 2, CW, rowH, depth == 0
                ? new float[]{0.99f, 0.99f, 1.0f}
                : new float[]{0.97f, 0.97f, 0.99f}, true);

        float x = indent;

        // Depth connector  \-
        if (depth > 0)
        {
            setFill(C_LGRAY);
            drawText("\\-", fR, 9, x - 10, yPos - 10);
        }

        // Required / optional indicator — small filled square, no text inside
        // Red square = required, grey square = optional
        Boolean required = f.getRequired();
        if (required != null)
        {
            float[] bc = required ? C_REQ_BG : C_OPT_BG;
            float sq = 7f;
            rect(x, yPos - rowH + 5, sq, sq, bc, true);
            x += sq + 5;
        }

        // Field name  (bold)
        String fname = san(f.getName());
        setFill(C_DARK);
        drawText(fname, fB, 9, x, yPos - 10);
        x += textWidth(fname, fB, 9) + 3;

        // Type  (gray, italic, in parentheses)
        String type = san(f.getType());
        if (!type.isEmpty())
        {
            setFill(C_GRAY);
            String typeStr = "(" + type + ")";
            drawText(typeStr, fI, 8, x, yPos - 10);
            x += textWidth(typeStr, fI, 8) + 5;
        }

        // Description  (normal, dark)
        String descRaw = san(f.getDescription());
        // Strip "FieldName.Example:..." patterns from description — cleaner output
        String descClean = cleanDescription(descRaw, san(f.getName()));
        if (!descClean.isEmpty())
        {
            setFill(new float[]{0.35f, 0.35f, 0.40f});
            String sep = "- "; // separator dash
            float sepW = textWidth(sep, fR, 8);
            float descMaxW = (ML + CW) - x - sepW - 4;
            if (descMaxW > 40)
            {
                drawText(sep, fR, 8, x, yPos - 10);
                x += sepW;
                String descLine = clip(descClean, fR, 8, descMaxW);
                drawText(descLine, fR, 8, x, yPos - 10);
                x += textWidth(descLine, fR, 8) + 4;
            }
        }

        // Example  (if requested and present)
        if (showExample && f.getExample() != null)
        {
            String ex = san(f.getExample());
            if (!ex.isEmpty() && !ex.equalsIgnoreCase("null")
                    && !ex.equalsIgnoreCase("undefined"))
            {
                float exMaxW = (ML + CW) - x - 6;
                if (exMaxW > 30)
                {
                    setFill(new float[]{0.55f, 0.35f, 0.10f});
                    String exStr = "e.g. " + clip(ex, fMono, 7, exMaxW - 30);
                    drawText(exStr, fMono, 7, x, yPos - 10);
                }
            }
        }

        setFill(C_BLACK);

        // Bottom border per row (very subtle)
        line(cs, ML + 6, yPos - rowH + 2, ML + CW - 6, yPos - rowH + 2, C_LGRAY, 0.3f);

        yPos -= rowH;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  FILTER SECTION  — Name + Type only, flat list
    // ══════════════════════════════════════════════════════════════════════════

    private void renderFilterSection(String label, List<FieldMeta> fields) throws IOException
    {
        if (fields == null || fields.isEmpty()) return;
        subHeading(label);

        // Two-column compact table: Name | Type
        float cw0 = CW * 0.45f, cw1 = CW * 0.55f;
        // header
        ensureSpace(16f);
        tableHeaderCell(ML, yPos - 14, cw0, 16, "Name");
        tableHeaderCell(ML + cw0, yPos - 14, cw1, 16, "Type");
        yPos -= 16;

        for (int i = 0; i < fields.size(); i++)
        {
            FieldMeta f = fields.get(i);
            float[] bg = (i % 2 == 0) ? C_WHITE : C_ROWALT;
            float rowH = 14f;
            ensureSpace(rowH + 2);
            tableDataCell(ML, yPos - rowH, cw0, rowH + 2, san(f.getName()), fB, bg);
            tableDataCell(ML + cw0, yPos - rowH, cw1, rowH + 2, san(f.getType()), fR, bg);
            yPos -= rowH + 1;
        }
        yPos -= 6;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  SUPPORTED FILTERS  — string list
    // ══════════════════════════════════════════════════════════════════════════

    private void renderStringListSection(String label, List<String> items) throws IOException
    {
        if (items == null || items.isEmpty()) return;
        subHeading(label);
        float cw = CW * 0.60f;
        ensureSpace(16f);
        tableHeaderCell(ML, yPos - 14, cw, 16, "Filter Name");
        yPos -= 16;
        for (int i = 0; i < items.size(); i++)
        {
            float[] bg = (i % 2 == 0) ? C_WHITE : C_ROWALT;
            ensureSpace(14f);
            tableDataCell(ML, yPos - 12, cw, 14, san(items.get(i)), fR, bg);
            yPos -= 13;
        }
        yPos -= 6;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  EXAMPLE REQUEST BLOCK  — placed AFTER all field sections
    // ══════════════════════════════════════════════════════════════════════════

    private void renderExampleBlock(String text) throws IOException
    {
        List<String> lines = new ArrayList<>();
        for (String raw : text.split("\\r?\\n", -1))
        {
            List<String> wrapped = wrap(san(raw), fMono, 8, CW - 22);
            lines.addAll(wrapped);
        }
        float blockH = lines.size() * (LH - 2) + 16;
        ensureSpace(blockH + 24);

        subHeading("Example Request");

        blockH = lines.size() * (LH - 2) + 14;
        rect(ML, yPos - blockH, CW, blockH, new float[]{0.97f, 0.97f, 0.97f}, true);
        // left accent stripe
        rect(ML, yPos - blockH, 3, blockH, C_ACCENT, true);
        // border
        rectStroke(ML, yPos - blockH, CW, blockH, C_LGRAY, 0.5f);

        float ty = yPos - 10;
        for (String line : lines)
        {
            if (ty < MB + 6)
            {
                newPage();
                ty = yPos - 10;
            }
            setFill(new float[]{0.10f, 0.28f, 0.55f});
            drawText(line, fMono, 8, ML + 8, ty);
            ty -= LH - 2;
        }
        setFill(C_BLACK);
        yPos -= blockH + 8;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  ENTITY SECTION
    // ══════════════════════════════════════════════════════════════════════════

    private void renderEntity(EntityMeta entity) throws IOException
    {
        String name = san(entity.getName(), "Entity");
        String desc = san(entity.getDescription());

        ensureSpace(80f);

        // Header bar
        float barH = 26f;
        rect(ML, yPos - barH, CW, barH, C_NAVY, true);
        setFill(C_ALITE);
        drawText("[Entity]", fBI, 9, ML + 8, yPos - 17);
        setFill(C_WHITE);
        drawText(name, fB, 12, ML + 62, yPos - 17);
        setFill(C_BLACK);
        yPos -= barH + 4;

        // Description — full text, wrapped, no clipping
        if (!desc.isEmpty())
        {
            // Strip HTML tags like <br>
            String cleanDesc = desc.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
            cleanDesc = san(cleanDesc);
            yPos -= 2;
            List<String> dlines = wrap(cleanDesc, fR, 10, CW - 8);
            for (String dl : dlines)
            {
                ensureSpace(LH + 2);
                setFill(C_DARK);
                drawText(dl, fR, 10, ML + 4, yPos);
                yPos -= LH;
            }
            yPos -= 6;
        }

        // Fields
        List<FieldMeta> fields = entity.getFields();
        if (fields != null && !fields.isEmpty())
        {
            subHeading("Fields");
            renderFieldList(fields, 0, false);
        }

        yPos -= 6;
        hRule(C_ALITE, 1f);
        yPos -= 14;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  TABLE CELL HELPERS
    // ══════════════════════════════════════════════════════════════════════════

    private void tableHeaderCell(float x, float y, float w, float h, String text)
            throws IOException
    {
        rect(x, y, w, h, C_THBG, true);
        rectStroke(x, y, w, h, new float[]{0.15f, 0.22f, 0.38f}, 0.4f);
        setFill(C_WHITE);
        drawText(clip(text, fB, 9, w - 8), fB, 9, x + 5, y + 5);
        setFill(C_BLACK);
    }

    private void tableDataCell(float x, float y, float w, float h,
                               String text, PDFont font, float[] bg) throws IOException
    {
        rect(x, y, w, h, bg, true);
        rectStroke(x, y, w, h, C_LGRAY, 0.4f);
        setFill(C_DARK);
        drawText(clip(text, font, 9, w - 8), font, 9, x + 5, y + 4);
        setFill(C_BLACK);
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  SUB-HEADING
    // ══════════════════════════════════════════════════════════════════════════

    private void subHeading(String text) throws IOException
    {
        ensureSpace(20f);
        rect(ML, yPos - 16, CW, 18, C_SBHEAD, true);
        rect(ML, yPos - 16, 3, 18, C_ACCENT, true);
        setFill(C_NAVY);
        drawText(text, fB, 9, ML + 9, yPos - 9);
        setFill(C_BLACK);
        yPos -= 20;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  PAGE MANAGEMENT
    // ══════════════════════════════════════════════════════════════════════════

    private void newPage() throws IOException
    {
        closePage();
        curPage = new PDPage(PDRectangle.A4);
        doc.addPage(curPage);
        cs = new PDPageContentStream(doc, curPage);
        pgNum++;
        yPos = PH - MT;
    }

    private void closePage() throws IOException
    {
        if (cs != null)
        {
            drawPageFooter(cs, footerTitle, String.valueOf(pgNum));
            cs.close();
            cs = null;
        }
    }

    private void ensureSpace(float needed) throws IOException
    {
        if (yPos - needed < MB + FOOTER_Y) newPage();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  FOOTER
    // ══════════════════════════════════════════════════════════════════════════

    private void drawPageFooter(PDPageContentStream s, String title, String pageNum)
            throws IOException
    {
        float fy = FOOTER_Y;
        line(s, ML, fy + 14, PW - MR, fy + 14, C_LGRAY, 0.5f);
        txt(s, clip(title, fI, 8, CW - 60), fI, 8, C_GRAY, ML, fy + 5);
        // Right-align page number
        String pg = "Page  " + pageNum;
        float pgW = textWidth(pg, fB, 8);
        txt(s, pg, fB, 8, C_ACCENT, PW - MR - pgW, fy + 5);
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  DRAWING PRIMITIVES  (instance helpers that use cs)
    // ══════════════════════════════════════════════════════════════════════════

    private void rect(float x, float y, float w, float h, float[] rgb, boolean fill)
            throws IOException
    {
        cs.setNonStrokingColor(rgb[0], rgb[1], rgb[2]);
        cs.addRect(x, y, w, h);
        if (fill) cs.fill();
        else cs.stroke();
    }

    private void rectStroke(float x, float y, float w, float h, float[] rgb, float lw)
            throws IOException
    {
        cs.setStrokingColor(rgb[0], rgb[1], rgb[2]);
        cs.setLineWidth(lw);
        cs.addRect(x, y, w, h);
        cs.stroke();
        cs.setStrokingColor(0f, 0f, 0f);
    }

    private void hRule(float[] rgb, float lw) throws IOException
    {
        line(cs, ML, yPos, ML + CW, yPos, rgb, lw);
    }

    private void setFill(float[] rgb) throws IOException
    {
        cs.setNonStrokingColor(rgb[0], rgb[1], rgb[2]);
    }

    private void drawText(String t, PDFont f, int sz, float x, float y) throws IOException
    {
        if (t == null || t.isEmpty()) return;
        String safe = sanitize(t);
        if (safe.isEmpty()) return;
        cs.beginText();
        cs.setFont(f, sz);
        cs.newLineAtOffset(x, y);
        cs.showText(safe);
        cs.endText();
    }

    private void drawTextCentered(String t, PDFont f, int sz, float x, float w, float y)
            throws IOException
    {
        float tw = textWidth(t, f, sz);
        drawText(t, f, sz, x + (w - tw) / 2f, y);
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  STATIC HELPERS (work on arbitrary PDPageContentStream)
    // ══════════════════════════════════════════════════════════════════════════

    private static void rect(PDPageContentStream s, float x, float y, float w, float h,
                             float[] rgb, boolean fill) throws IOException
    {
        s.setNonStrokingColor(rgb[0], rgb[1], rgb[2]);
        s.addRect(x, y, w, h);
        if (fill) s.fill();
        else s.stroke();
    }

    private static void line(PDPageContentStream s, float x1, float y1, float x2, float y2,
                             float[] rgb, float lw) throws IOException
    {
        s.setStrokingColor(rgb[0], rgb[1], rgb[2]);
        s.setLineWidth(lw);
        s.moveTo(x1, y1);
        s.lineTo(x2, y2);
        s.stroke();
        s.setStrokingColor(0f, 0f, 0f);
    }

    private static void txt(PDPageContentStream s, String t, PDFont f, int sz,
                            float[] rgb, float x, float y) throws IOException
    {
        if (t == null || t.isEmpty()) return;
        // Sanitize to WinAnsi before showText — prevents IllegalArgumentException for non-Latin chars
        StringBuilder sb = new StringBuilder(t.length());
        for (char c : t.toCharArray())
        {
            if (c < 32) continue;
            switch (c)
            {
                case '\u2018':
                case '\u2019':
                    sb.append('\'');
                    break;
                case '\u201C':
                case '\u201D':
                    sb.append('"');
                    break;
                case '\u2013':
                    sb.append('-');
                    break;
                case '\u2014':
                    sb.append("--");
                    break;
                case '\u2026':
                    sb.append("...");
                    break;
                case '\u2022':
                    sb.append('*');
                    break;
                case '\u2192':
                    sb.append("->");
                    break;
                case '\u2514':
                    sb.append("\\-");
                    break;
                case '\u00A0':
                    sb.append(' ');
                    break;
                default:
                    sb.append(c <= 0xFF ? c : '?');
            }
        }
        String safe = sb.toString();
        if (safe.isEmpty()) return;
        s.setNonStrokingColor(rgb[0], rgb[1], rgb[2]);
        s.beginText();
        s.setFont(f, sz);
        s.newLineAtOffset(x, y);
        s.showText(safe);
        s.endText();
        s.setNonStrokingColor(0f, 0f, 0f);
    }

    private static void txtCentered(PDPageContentStream s, String t, PDFont f, int sz,
                                    float[] rgb, float x, float w, float y) throws IOException
    {
        float tw = textWidth(t, f, sz);
        txt(s, t, f, sz, rgb, x + (w - tw) / 2f, y);
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  TEXT UTILITIES
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Strip "FieldName.Example:value" patterns from auto-generated descriptions.
     * Many descriptions look like "Country Code.Example:CODE_001" — we strip the example part.
     */
    private String cleanDescription(String desc, String fieldName)
    {
        if (desc == null || desc.isEmpty()) return "";
        // Pattern: remove ".Example:..." suffix
        String cleaned = desc.replaceAll("\\.?Example:[^.]*", "").trim();
        // If the result is just the field name (transformed), suppress it
        if (cleaned.isEmpty()) return "";
        // If the cleaned text closely matches the field name, it adds no value
        String simplified = cleaned.replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
        String fname2 = fieldName.replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
        if (simplified.equals(fname2)) return "";
        return cleaned;
    }

    private static float textWidth(String text, PDFont font, int size)
    {
        if (text == null || text.isEmpty()) return 0;
        try
        {
            return font.getStringWidth(text) / 1000f * size;
        } catch (Exception e)
        {
            return text.length() * size * 0.55f;
        }
    }

    private String clip(String text, PDFont font, int size, float maxW)
    {
        if (text == null || text.isEmpty()) return "";
        try
        {
            if (textWidth(text, font, size) <= maxW) return text;
            while (text.length() > 1)
            {
                text = text.substring(0, text.length() - 1);
                if (textWidth(text + "...", font, size) <= maxW) return text + "...";
            }
        } catch (Exception ignored)
        {
        }
        return text;
    }

    private List<String> wrap(String text, PDFont font, int size, float maxW)
    {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty())
        {
            out.add("");
            return out;
        }
        for (String para : text.split("\\r?\\n", -1))
        {
            String safe = san(para);
            String[] words = safe.split(" ", -1);
            StringBuilder cur = new StringBuilder();
            for (String w : words)
            {
                String cand = cur.length() == 0 ? w : cur + " " + w;
                if (textWidth(cand, font, size) <= maxW)
                {
                    cur = new StringBuilder(cand);
                }
                else
                {
                    if (cur.length() > 0) out.add(cur.toString());
                    cur = new StringBuilder(w);
                }
            }
            if (cur.length() > 0) out.add(cur.toString());
        }
        if (out.isEmpty()) out.add("");
        return out;
    }

    /**
     * Sanitize to WinAnsiEncoding (PDType1Font safe)
     */
    private String san(Object val)
    {
        if (val == null) return "";
        return sanitize(val.toString().trim());
    }

    private String san(Object val, String fallback)
    {
        String r = san(val);
        return r.isEmpty() ? fallback : r;
    }

    private String sanitize(String t)
    {
        if (t == null) return "";
        StringBuilder sb = new StringBuilder(t.length());
        for (char c : t.toCharArray())
        {
            if (c < 32) continue;
            switch (c)
            {
                case '\u2018':
                case '\u2019':
                    sb.append('\'');
                    break;
                case '\u201C':
                case '\u201D':
                    sb.append('"');
                    break;
                case '\u2013':
                    sb.append('-');
                    break;
                case '\u2014':
                    sb.append("--");
                    break;
                case '\u2026':
                    sb.append("...");
                    break;
                case '\u2022':
                    sb.append('*');
                    break;
                case '\u2192':
                    sb.append("->");
                    break;
                case '\u2514':
                    sb.append("\\-");
                    break;
                case '\u00A0':
                    sb.append(' ');
                    break;
                default:
                    sb.append(c <= 0xFF ? c : '?');
            }
        }
        return sb.toString();
    }

    private float[] methodColor(String m)
    {
        if (m == null) return C_OTHER;
        switch (m.toUpperCase())
        {
            case "GET":
                return C_GET;
            case "POST":
                return C_POST;
            case "PUT":
                return C_PUT;
            case "PATCH":
                return C_PATCH;
            case "DELETE":
                return C_DELETE;
            default:
                return C_OTHER;
        }
    }
}