package com.dtflys.forest.test.http;

import com.dtflys.forest.exceptions.ForestRuntimeException;
import com.dtflys.forest.http.ForestResponse;
import com.dtflys.forest.lifecycles.file.DownloadLifeCycle;
import org.junit.Test;

import java.io.File;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A server-supplied Content-Disposition filename must not escape the
 * download directory (path traversal via "../" or an absolute path).
 */
public class TestDownloadFilePath {

    private ForestResponse responseWithDisposition(String disposition) {
        ForestResponse response = new ForestResponse(null, null, null, false) {
            @Override
            public void close() {
            }

            @Override
            public java.io.InputStream getInputStream() {
                return null;
            }

            @Override
            public byte[] getByteArray() {
                return new byte[0];
            }

            @Override
            public boolean isReceivedResponseData() {
                return false;
            }
        };
        response.getHeaders().put("Content-Disposition", disposition);
        return response;
    }

    @Test
    public void testGetFilenameStripsTraversal() {
        assertThat(responseWithDisposition("attachment; filename=\"../../../poc/pwned.txt\"").getFilename())
                .isEqualTo("pwned.txt");
        assertThat(responseWithDisposition("attachment; filename=\"..\\..\\poc\\pwned.txt\"").getFilename())
                .isEqualTo("pwned.txt");
        assertThat(responseWithDisposition("attachment; filename=\"/etc/passwd\"").getFilename())
                .isEqualTo("passwd");
        assertThat(responseWithDisposition("attachment; filename=\"report.pdf\"").getFilename())
                .isEqualTo("report.pdf");
    }

    @Test
    public void testResolveDownloadFileRejectsEscape() throws Exception {
        File dir = new File(System.getProperty("java.io.tmpdir"), "forest-download-test");
        assertThat(DownloadLifeCycle.resolveDownloadFile(dir, "report.pdf"))
                .isEqualTo(new File(dir.getCanonicalFile(), "report.pdf"));
        assertThat(DownloadLifeCycle.resolveDownloadFile(dir, "sub/report.pdf").getCanonicalPath())
                .startsWith(dir.getCanonicalPath() + File.separator);
        assertThatThrownBy(() -> DownloadLifeCycle.resolveDownloadFile(dir, "../pwned.txt"))
                .isInstanceOf(ForestRuntimeException.class);
        assertThatThrownBy(() -> DownloadLifeCycle.resolveDownloadFile(dir, "/etc/passwd"))
                .isInstanceOf(ForestRuntimeException.class);
        assertThatThrownBy(() -> DownloadLifeCycle.resolveDownloadFile(dir, ".."))
                .isInstanceOf(ForestRuntimeException.class);
    }
}
