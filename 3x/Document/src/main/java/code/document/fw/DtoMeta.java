/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package code.document.fw;

import java.io.Serializable;
import java.util.List;

/**
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
public class DtoMeta implements Serializable
{
    private String name;

    private String description;

    private List<FieldMeta> fields;

    public DtoMeta()
    {
    }

    public DtoMeta(String name, List<FieldMeta> fields)
    {
        this.name = name;
        this.fields = fields;
    }

    public String getName()
    {
        return name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public List<FieldMeta> getFields()
    {
        return fields;
    }

    public void setFields(List<FieldMeta> fields)
    {
        this.fields = fields;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

}
