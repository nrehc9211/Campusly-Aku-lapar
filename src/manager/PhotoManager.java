package manager;

import exception.InvalidInputException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Base64;
import util.FileManager;
import util.TextUtil;

/**
 * Saves photos uploaded from the web page into the uploads/ folder.
 * The browser sends the picture as a "data URL" (data:image/png;base64,....);
 * Java checks the type and size, decodes it with java.util.Base64 (part of the JDK,
 * not a Collection) and writes the bytes to uploads/<postId>.png. Only the file name
 * is stored in posts.txt.
 */
public class PhotoManager {
    public static final int MAX_BYTES = 5 * 1024 * 1024;   // 5 MB

    /** Returns the saved file name, or "" if no photo was sent. */
    public String savePhoto(String postId, String dataUrl) throws InvalidInputException {
        if (TextUtil.isBlank(dataUrl)) {
            return "";
        }
        String ext;
        if (dataUrl.startsWith("data:image/png;base64,")) {
            ext = ".png";
        } else if (dataUrl.startsWith("data:image/jpeg;base64,") || dataUrl.startsWith("data:image/jpg;base64,")) {
            ext = ".jpg";
        } else {
            throw new InvalidInputException("Photo must be a JPG or PNG image.");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(dataUrl.substring(dataUrl.indexOf(',') + 1));
        } catch (IllegalArgumentException e) {
            throw new InvalidInputException("The photo could not be read. Please choose it again.");
        }
        if (bytes.length > MAX_BYTES) {
            throw new InvalidInputException("Photo is too big (max 5 MB).");
        }
        String name = postId + ext;
        File folder = new File(FileManager.UPLOADS_DIR);
        if (!folder.exists()) {
            folder.mkdirs();
        }
        try (FileOutputStream out = new FileOutputStream(new File(folder, name))) {
            out.write(bytes);
        } catch (IOException e) {
            throw new InvalidInputException("The photo could not be saved: " + e.getMessage());
        }
        return name;
    }

    /** Removes a post's photo file (when the post is deleted). */
    public void deletePhoto(String fileName) {
        if (!TextUtil.isBlank(fileName)) {
            new File(FileManager.UPLOADS_DIR, fileName).delete();
        }
    }
}
