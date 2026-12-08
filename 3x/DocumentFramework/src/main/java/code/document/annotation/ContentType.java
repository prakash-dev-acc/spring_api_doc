package code.document.annotation;

/**
 * Supported request/response content types for @APIDoc.
 * Each constant carries its canonical MIME type string.
 *
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
public enum ContentType
{
    JSON("application/json"),

    FORM_URLENCODED("application/x-www-form-urlencoded"),

    MULTIPART("multipart/form-data"),

    XML("application/xml"),

    TEXT_PLAIN("text/plain"),

    NONE("");

    private final String name;

    ContentType(String mimeType)
    {
        this.name = mimeType;
    }

    public String getName()
    {
        return name;
    }

    /**
     * True for the two form-encoded flavors — used to decide whether
     * formParams() should drive the tester's Body panel.
     */
    public boolean isForm()
    {
        return this == FORM_URLENCODED || this == MULTIPART;
    }

    @Override
    public String toString()
    {
        return name;
    }
}
