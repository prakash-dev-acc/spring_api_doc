package code.document.fw;

/**
 * @author Prakasha.prusty
 * 02-Mar-2026
 */
public class ResponseModel
{
    private final int code;
    private final String description;
    private String exmple;

    private ResponseModel(int code, String description, String example)
    {
        this.code = code;
        this.description = description;
        this.exmple = example;
    }

    public static ResponseModel create(int code, String description, String example)
    {
        return new ResponseModel(code, description, example);
    }

    public static ResponseModel create(int code, String description)
    {
        return new ResponseModel(code, description, null);
    }

    public int getCode()
    {
        return code;
    }

    public String getDescription()
    {
        return description;
    }

    public String getExmple()
    {
        return exmple;
    }
}
