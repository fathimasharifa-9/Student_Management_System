import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import javax.servlet.ReadListener;
import javax.servlet.WriteListener;
import javax.servlet.ServletInputStream;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.*;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ServletAdapter implements HttpHandler {
    private final HttpServlet servlet;

    public ServletAdapter(HttpServlet servlet) {
        this.servlet = servlet;
        try {
            servlet.init();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        int[] statusCodeHolder = new int[]{200};
        ByteArrayOutputStream responseBody = new ByteArrayOutputStream();

        try {
            HttpServletRequest request = createRequestProxy(exchange);
            HttpServletResponse response = createResponseProxy(exchange, statusCodeHolder, responseBody);

            servlet.service(request, response);
        } catch (Exception e) {
            e.printStackTrace();
            String errResponse = "{\"error\":\"Internal Server Error: " + e.getMessage() + "\"}";
            byte[] errBytes = errResponse.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.sendResponseHeaders(500, errBytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(errBytes);
            }
            return;
        }

        byte[] bytes = responseBody.toByteArray();
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");

        int status = statusCodeHolder[0];
        if (status == 204 || bytes.length == 0) {
            exchange.sendResponseHeaders(status, -1);
        } else {
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private HttpServletRequest createRequestProxy(HttpExchange exchange) {
        return (HttpServletRequest) Proxy.newProxyInstance(
            HttpServletRequest.class.getClassLoader(),
            new Class<?>[]{HttpServletRequest.class},
            new InvocationHandler() {
                private final Map<String, String[]> parameterMap = parseRequestParameters(exchange);

                @Override
                public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                    String name = method.getName();
                    switch (name) {
                        case "getMethod":
                            return exchange.getRequestMethod();
                        case "getRequestURI":
                            return exchange.getRequestURI().getPath();
                        case "getRequestURL":
                            return new StringBuffer("http://localhost:8080" + exchange.getRequestURI().toString());
                        case "getPathInfo":
                            return exchange.getRequestURI().getPath();
                        case "getQueryString":
                            return exchange.getRequestURI().getQuery();
                        case "getInputStream":
                            return new ServletInputStream() {
                                private final InputStream is = exchange.getRequestBody();
                                @Override
                                public int read() throws IOException {
                                    return is.read();
                                }
                                @Override
                                public boolean isFinished() {
                                    return false;
                                }
                                @Override
                                public boolean isReady() {
                                    return true;
                                }
                                @Override
                                public void setReadListener(ReadListener readListener) {
                                }
                            };
                        case "getReader":
                            return new BufferedReader(new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8));
                        case "getParameter":
                            String[] vals = parameterMap.get((String) args[0]);
                            return (vals != null && vals.length > 0) ? vals[0] : null;
                        case "getParameterValues":
                            return parameterMap.get((String) args[0]);
                        case "getParameterMap":
                            return parameterMap;
                        case "getParameterNames":
                            return Collections.enumeration(parameterMap.keySet());
                        case "getHeader":
                            return exchange.getRequestHeaders().getFirst((String) args[0]);
                        case "getHeaders":
                            List<String> list = exchange.getRequestHeaders().get((String) args[0]);
                            return Collections.enumeration(list != null ? list : Collections.emptyList());
                        case "getHeaderNames":
                            return Collections.enumeration(exchange.getRequestHeaders().keySet());
                        case "getContentType":
                            return exchange.getRequestHeaders().getFirst("Content-Type");
                        case "getContentLength":
                            String len = exchange.getRequestHeaders().getFirst("Content-Length");
                            return len != null ? Integer.parseInt(len) : -1;
                        case "getCharacterEncoding":
                            return "UTF-8";
                        case "setAttribute":
                            return null;
                        case "getAttribute":
                            return null;
                        default:
                            if (method.getReturnType().equals(String.class)) return "";
                            if (method.getReturnType().equals(Integer.TYPE)) return 0;
                            if (method.getReturnType().equals(Boolean.TYPE)) return false;
                            return null;
                    }
                }
            }
        );
    }

    private HttpServletResponse createResponseProxy(HttpExchange exchange, int[] statusCodeHolder, ByteArrayOutputStream responseBody) {
        return (HttpServletResponse) Proxy.newProxyInstance(
            HttpServletResponse.class.getClassLoader(),
            new Class<?>[]{HttpServletResponse.class},
            new InvocationHandler() {
                private PrintWriter writer;
                private ServletOutputStream sos;

                @Override
                public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                    String name = method.getName();
                    switch (name) {
                        case "setStatus":
                            statusCodeHolder[0] = (int) args[0];
                            return null;
                        case "sendError":
                            statusCodeHolder[0] = (int) args[0];
                            if (args.length > 1 && args[1] != null) {
                                responseBody.reset();
                                responseBody.write(((String) args[1]).getBytes(StandardCharsets.UTF_8));
                            }
                            return null;
                        case "setContentType":
                            exchange.getResponseHeaders().set("Content-Type", (String) args[0]);
                            return null;
                        case "setHeader":
                            exchange.getResponseHeaders().set((String) args[0], (String) args[1]);
                            return null;
                        case "addHeader":
                            exchange.getResponseHeaders().add((String) args[0], (String) args[1]);
                            return null;
                        case "getOutputStream":
                            if (sos == null) {
                                sos = new ServletOutputStream() {
                                    @Override
                                    public void write(int b) throws IOException {
                                        responseBody.write(b);
                                    }
                                    @Override
                                    public boolean isReady() {
                                        return true;
                                    }
                                    @Override
                                    public void setWriteListener(WriteListener writeListener) {
                                    }
                                };
                            }
                            return sos;
                        case "getWriter":
                            if (writer == null) {
                                writer = new PrintWriter(new OutputStreamWriter(responseBody, StandardCharsets.UTF_8), true);
                            }
                            return writer;
                        case "setCharacterEncoding":
                            return null;
                        case "addCookie":
                            return null;
                        case "containsHeader":
                            return exchange.getResponseHeaders().containsKey((String) args[0]);
                        default:
                            return null;
                    }
                }
            }
        );
    }

    private static Map<String, String[]> parseRequestParameters(HttpExchange exchange) {
        Map<String, List<String>> temp = new HashMap<>();
        String query = exchange.getRequestURI().getQuery();
        parseQuery(query, temp);

        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod()) && 
            contentType != null && contentType.contains("application/x-www-form-urlencoded")) {
            try {
                InputStream is = exchange.getRequestBody();
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int read;
                while ((read = is.read(buffer)) != -1) {
                    baos.write(buffer, 0, read);
                }
                String body = baos.toString("UTF-8");
                parseQuery(body, temp);
            } catch (IOException e) {
                // ignore
            }
        }

        Map<String, String[]> result = new HashMap<>();
        for (Map.Entry<String, List<String>> entry : temp.entrySet()) {
            result.put(entry.getKey(), entry.getValue().toArray(new String[0]));
        }
        return result;
    }

    private static void parseQuery(String query, Map<String, List<String>> temp) {
        if (query == null || query.isEmpty()) return;
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf("=");
            try {
                String key = URLDecoder.decode(idx > 0 ? pair.substring(0, idx) : pair, "UTF-8");
                String value = URLDecoder.decode(idx > 0 && pair.length() > idx + 1 ? pair.substring(idx + 1) : "", "UTF-8");
                temp.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
            } catch (UnsupportedEncodingException e) {
                // ignore
            }
        }
    }
}
