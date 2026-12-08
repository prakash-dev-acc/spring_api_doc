package code.document.fw;

import java.io.Serializable;

/**
 * Represents a single possible HTTP response outcome (status code + meaning)
 * for an API, as declared via @Response inside @APIDoc(responces = {...}).
 */
/**
 * @author Prakasha.prusty
 * 02-Mar-2026
 */
public class ResponseCodeMeta implements Serializable
{
    private Integer code;

    private String description;

    public ResponseCodeMeta()
    {
    }

    public ResponseCodeMeta(Integer code, String description)
    {
        this.code = code;
        this.description = description;
    }

    public Integer getCode()
    {
        return code;
    }

    public void setCode(Integer Code)
    {
        this.code = Code;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String Description)
    {
        this.description = Description;
    }
}