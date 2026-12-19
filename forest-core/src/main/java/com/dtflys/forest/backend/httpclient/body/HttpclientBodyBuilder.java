package com.dtflys.forest.backend.httpclient.body;

import com.dtflys.forest.backend.body.AbstractBodyBuilder;
import com.dtflys.forest.converter.json.ForestJsonConverter;
import com.dtflys.forest.handler.LifeCycleHandler;
import com.dtflys.forest.http.ForestRequest;
import com.dtflys.forest.http.ForestRequestBody;
import com.dtflys.forest.http.body.NameValueRequestBody;
import com.dtflys.forest.http.body.ObjectRequestBody;
import com.dtflys.forest.mapping.MappingTemplate;
import com.dtflys.forest.multipart.ForestMultipart;
import com.dtflys.forest.utils.MultipartFileNameUtils;
import com.dtflys.forest.utils.StringUtils;
import org.apache.http.HttpEntity;
import org.apache.http.client.methods.HttpEntityEnclosingRequestBase;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.entity.mime.HttpMultipartMode;
import org.apache.http.entity.mime.MultipartEntityBuilder;
import org.apache.http.entity.mime.content.AbstractContentBody;

import java.net.URLConnection;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * HttpClient后端的请求Body构造器
 *
 * @author gongjun[jun.gong@thebeastshop.com]
 * @since 2017-05-19 14:52
 */
public class HttpclientBodyBuilder<T extends HttpEntityEnclosingRequestBase> extends AbstractBodyBuilder<T> {


    @Override
    protected void setStringBody(
            T httpReq,
            ForestRequest request,
            String text,
            String charset,
            com.dtflys.forest.backend.ContentType mineContentType,
            String contentType,
            boolean mergeCharset) {
        StringEntity entity = new StringEntity(text, charset);
        if (charset == null && mergeCharset) {
            if (!contentType.contains("charset=")) {
                contentType = contentType + ";charset=" + charset;
            } else {
                String[] strs = contentType.split("charset=");
                contentType = strs[0] + "charset=" + charset;
            }
            entity.setContentEncoding(charset);
        }
        entity.setContentType(contentType);
        httpReq.setEntity(entity);
    }

    private void addMultipart(MultipartEntityBuilder entityBuilder,
                              String name, Object value, String contentType,
                              Charset charset, ForestJsonConverter jsonConverter) {
        if (value == null) {
            return;
        }
        if (StringUtils.isEmpty(contentType)) {
            contentType = "text/plain";
        }
        String text =  MappingTemplate.getParameterValue(jsonConverter, value);
        ContentType itemContentType = ContentType.create(contentType, charset);
        entityBuilder.addTextBody(name, text, itemContentType);
    }


    @Override
    protected void setFileBody(T httpReq,
                               ForestRequest request,
                               Charset charset,
                               String contentType,
                               LifeCycleHandler lifeCycleHandler) {
        String boundary = request.getBoundary();

        MultipartEntityBuilder entityBuilder = MultipartEntityBuilder.create();
        if (StringUtils.isNotEmpty(boundary)) {
            entityBuilder.setBoundary(boundary);
        }
        // 解决文件名乱码问题
        ForestJsonConverter jsonConverter = request.getConfiguration().getJsonConverter();
        Charset httpCharset = charset;
        Charset itemCharset = StandardCharsets.UTF_8;
        if (charset != null) {
            itemCharset = charset;
        }
        boolean needSetMode = false;
        for (ForestRequestBody item : request.body()) {
            if (item instanceof NameValueRequestBody) {
                needSetMode = true;
                NameValueRequestBody nameValueItem = (NameValueRequestBody) item;
                String name = nameValueItem.getName();
                Object value = nameValueItem.getValue();
                String partContentType = nameValueItem.getContentType();
                addMultipart(entityBuilder, name, value, partContentType, itemCharset, jsonConverter);

            } else if (item instanceof ObjectRequestBody) {
                Object obj = ((ObjectRequestBody) item).getObject();
                if (obj == null) {
                    continue;
                }
                needSetMode = true;
                Map<String, Object> attrs = jsonConverter.convertObjectToMap(obj, request);
                for (Map.Entry<String, Object> entry : attrs.entrySet()) {
                    String name = entry.getKey();
                    Object value = entry.getValue();
                    addMultipart(entityBuilder, name, value, null, itemCharset, jsonConverter);
                }
            }
        }
        List<ForestMultipart> multiparts = request.getMultiparts();
        boolean hasNonAsciiFileName = false;
        for (ForestMultipart multipart : multiparts) {
            if (MultipartFileNameUtils.hasNonAscii(multipart.getOriginalFileName())) {
                hasNonAsciiFileName = true;
                break;
            }
        }
        if (needSetMode || hasNonAsciiFileName) {
            // RFC6532 mode writes the RFC 5987 filename* form, so a non-ASCII
            // file name survives receivers that parse part headers as Latin-1.
            entityBuilder.setCharset(hasNonAsciiFileName && httpCharset == null
                    ? StandardCharsets.UTF_8 : httpCharset);
            entityBuilder.setMode(HttpMultipartMode.RFC6532);
        }
        for (ForestMultipart multipart : multiparts) {
            String name = multipart.getName();
            String fileName = multipart.getOriginalFileName();
            String partContentType = multipart.getContentType();

            ContentType ctype = null;

            if (StringUtils.isNotEmpty(partContentType)) {
                ctype = ContentType.create(partContentType, httpCharset);
            }
            if (ctype == null) {
                String mimeType = URLConnection.guessContentTypeFromName(fileName);
                if (mimeType == null) {
                    // guess this is a video uploading
                    ctype = ContentType.create(com.dtflys.forest.backend.ContentType.MULTIPART_FORM_DATA, httpCharset);
                } else {
                    ctype = ContentType.create(mimeType);
                }
            }
            AbstractContentBody contentBody = null;
            if (multipart.isFile()) {
                contentBody = new HttpclientMultipartFileBody(request, multipart.getFile(), ctype, fileName, lifeCycleHandler);
            } else {
                contentBody = new HttpclientMultipartCommonBody(request, multipart, ctype, fileName, lifeCycleHandler);
            }
            entityBuilder.addPart(name, contentBody);
        }
        HttpEntity entity = entityBuilder.build();
        httpReq.setEntity(entity);
    }


    @Override
    protected void setBinaryBody(T httpReq,
                                 ForestRequest request,
                                 String charset,
                                 String contentTypeWithoutParams,
                                 final com.dtflys.forest.backend.ContentType mineContentType,
                                 byte[] bytes,
                                 boolean mergeCharset) {
        if (StringUtils.isBlank(contentTypeWithoutParams) ) {
            contentTypeWithoutParams = ContentType.APPLICATION_OCTET_STREAM.toString();
        }
        if (charset == null && mergeCharset) {
            if (!contentTypeWithoutParams.contains("charset=")) {
                contentTypeWithoutParams = contentTypeWithoutParams + ";charset=" + charset;
            } else {
                String[] strs = contentTypeWithoutParams.split("charset=");
                contentTypeWithoutParams = strs[0] + "charset=" + charset;
            }
        }
        ContentType ctype = ContentType.create(contentTypeWithoutParams, charset);
        HttpEntity entity = new ByteArrayEntity(bytes, ctype);
        httpReq.setEntity(entity);
    }


}
