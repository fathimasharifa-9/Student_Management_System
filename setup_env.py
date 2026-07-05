import os
import urllib.request
import zipfile
import shutil

PROJECT_DIR = os.path.dirname(os.path.abspath(__file__))
LIB_DIR = os.path.join(PROJECT_DIR, "lib")
JDK_DIR = os.path.join(PROJECT_DIR, "jdk")

JDBC_URL = "https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.45.3.0/sqlite-jdbc-3.45.3.0.jar"
# Adoptium Temurin JDK 21 Windows x64 ZIP
JDK_URL = "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse?project=jdk"

def download_file(url, dest_path):
    print(f"Downloading {url} to {dest_path}...")
    headers = {'User-Agent': 'Mozilla/5.0'}
    req = urllib.request.Request(url, headers=headers)
    with urllib.request.urlopen(req) as response, open(dest_path, 'wb') as out_file:
        length = response.getheader('content-length')
        if length:
            length = int(length)
            block_size = 1024 * 1024
            downloaded = 0
            while True:
                buffer = response.read(block_size)
                if not buffer:
                    break
                downloaded += len(buffer)
                out_file.write(buffer)
                percent = int(downloaded * 100 / length)
                print(f"\rProgress: {percent}% ({downloaded // (1024*1024)}MB / {length // (1024*1024)}MB)", end="")
            print()
        else:
            out_file.write(response.read())
            print("Download completed (unknown size).")

def main():
    os.makedirs(LIB_DIR, exist_ok=True)
    
    # 1. Download SQLite JDBC Driver and SLF4J Logging dependencies
    jdbc_path = os.path.join(LIB_DIR, "sqlite-jdbc.jar")
    if not os.path.exists(jdbc_path):
        download_file(JDBC_URL, jdbc_path)
    else:
        print("SQLite JDBC driver already exists.")

    slf4j_api_path = os.path.join(LIB_DIR, "slf4j-api.jar")
    if not os.path.exists(slf4j_api_path):
        download_file("https://repo1.maven.org/maven2/org/slf4j/slf4j-api/1.7.36/slf4j-api-1.7.36.jar", slf4j_api_path)
    else:
        print("slf4j-api already exists.")

    slf4j_simple_path = os.path.join(LIB_DIR, "slf4j-simple.jar")
    if not os.path.exists(slf4j_simple_path):
        download_file("https://repo1.maven.org/maven2/org/slf4j/slf4j-simple/1.7.36/slf4j-simple-1.7.36.jar", slf4j_simple_path)
    else:
        print("slf4j-simple already exists.")
        
    servlet_api_path = os.path.join(LIB_DIR, "javax.servlet-api.jar")
    if not os.path.exists(servlet_api_path):
        download_file("https://repo1.maven.org/maven2/javax/servlet/javax.servlet-api/4.0.1/javax.servlet-api-4.0.1.jar", servlet_api_path)
    else:
        print("javax.servlet-api already exists.")

    flatlaf_path = os.path.join(LIB_DIR, "flatlaf.jar")
    if not os.path.exists(flatlaf_path):
        download_file("https://repo1.maven.org/maven2/com/formdev/flatlaf/3.4.1/flatlaf-3.4.1.jar", flatlaf_path)
    else:
        print("flatlaf already exists.")
        
    # 2. Download and Extract JDK
    if os.path.exists(JDK_DIR):
        print("JDK folder already exists. Skipping JDK download.")
    else:
        jdk_zip = os.path.join(PROJECT_DIR, "jdk.zip")
        if not os.path.exists(jdk_zip):
            download_file(JDK_URL, jdk_zip)
        
        print("Extracting JDK...")
        temp_extract_dir = os.path.join(PROJECT_DIR, "jdk_temp")
        os.makedirs(temp_extract_dir, exist_ok=True)
        
        with zipfile.ZipFile(jdk_zip, 'r') as zip_ref:
            zip_ref.extractall(temp_extract_dir)
            
        # Find the root folder inside the extracted files
        extracted_folders = [f for f in os.listdir(temp_extract_dir) if os.path.isdir(os.path.join(temp_extract_dir, f))]
        if extracted_folders:
            root_extracted_folder = os.path.join(temp_extract_dir, extracted_folders[0])
            shutil.move(root_extracted_folder, JDK_DIR)
            print(f"JDK successfully set up in {JDK_DIR}")
        else:
            print("Error: Could not find JDK extracted folder structure.")
            
        # Cleanup
        shutil.rmtree(temp_extract_dir, ignore_errors=True)
        try:
            os.remove(jdk_zip)
        except OSError:
            pass

    print("Setup completed successfully.")

if __name__ == "__main__":
    main()
