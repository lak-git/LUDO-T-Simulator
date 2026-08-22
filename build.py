import logging
import os
import shutil
import subprocess
import sys
import time
from typing import List, Dict, Callable


type Function = Callable[[], None]

SRC_DIR = "src"
BIN_DIR = "bin"
MAIN_CLASS = "Main"
JAR_NAME = "App.jar"


class ColoredFormatter(logging.Formatter):    
    GREY = "\x1b[38;20m"
    GREEN = "\x1b[32;20m"
    YELLOW = "\x1b[33;20m"
    RED = "\x1b[31;20m"
    BOLD_RED = "\x1b[31;1m"
    RESET = "\x1b[0m"
    
    LEVEL_COLORS = {
        logging.DEBUG: GREY,
        logging.INFO: GREEN,
        logging.WARNING: YELLOW,
        logging.ERROR: RED,
        logging.CRITICAL: BOLD_RED
    }
    def format(self, record):
        color = self.LEVEL_COLORS.get(record.levelno, self.RESET)
        
        log_format = f"{color}[%(levelname)s]{self.RESET} %(message)s"        
        formatter = logging.Formatter(log_format)

        return formatter.format(record)


def main() -> None:
    if len(sys.argv) < 2:
        print_usage()
        sys.exit(1)

    command = sys.argv[1].lower().strip()
    executables: Dict[str, Function] = {
        "compile": compile_project,
        "run": run_project,
        "jar": package_jar,
        "clean": clean_project
    }

    try:
        executables[command]()
    except KeyError:
        logging.warning(f'Unknown command: "{command}"')
        print_usage()
    except Exception as e:
        logging.error(f"An unknown error occurred: {e}")
        sys.exit(1)


def find_java_files(src_dir) -> List[str]:
    java_files: List[str] = []
    for root, _, files in os.walk(src_dir):
        for file in files:
            if file.endswith(".java"):
                java_files.append(os.path.join(root, file))
    return java_files


def compile_project() -> None:
    logging.info("Compiling Java source files...")
    start_time: float = time.perf_counter()
    java_files: List[str] = find_java_files(SRC_DIR)

    if not java_files:
        logging.error(f"No `.java` files found in '{SRC_DIR}' directory.")
        sys.exit(1)

    os.makedirs(BIN_DIR, exist_ok=True)

    # Run javac command
    cmd: List[str] = ["javac", "-d", BIN_DIR] + java_files
    result = subprocess.run(cmd)

    elapsed_time: float = time.perf_counter() - start_time
    if result.returncode == 0:
        logging.info(f"Compilation successful. Binaries placed in '{BIN_DIR}/'")
        logging.info(f"Compilation time: {elapsed_time:.4f} seconds")
    else:
        logging.error("Compilation failed.")
        logging.error(f"Elapsed time before failure: {elapsed_time:.4f} seconds")
        sys.exit(1)


def run_project() -> None:
    compile_project()
    logging.info(f"Running {MAIN_CLASS}...")

    # Run java command
    cmd: List[str] = ["java", "-cp", BIN_DIR, MAIN_CLASS]
    subprocess.run(cmd)


def package_jar() -> None:
    compile_project()
    logging.info(f"Packaging into {JAR_NAME}...")

    # Run jar creation command
    cmd: List[str] = ["jar", "cfe", JAR_NAME, MAIN_CLASS, "-C", BIN_DIR, "."]
    result = subprocess.run(cmd)

    if result.returncode == 0:
        logging.info(f"Created executable package: {JAR_NAME}")
    else:
        logging.error("Failed to create JAR file.")


def clean_project():
    logging.info("Cleaning project files...")
    if os.path.exists(BIN_DIR):
        shutil.rmtree(BIN_DIR)
    if os.path.exists(JAR_NAME):
        os.remove(JAR_NAME)
    logging.info("Clean finished.")


def print_usage():
    text: str = """
    Usage: python build.py [command]
    Available commands:
        compile  : Compiles your Java files
        run      : Compiles and executes the project
        jar      : Compiles and creates a runnable JAR package
        clean    : Deletes build artifacts and files
    """
    print(text)


if __name__ == "__main__":
    console_handler = logging.StreamHandler()
    console_handler.setFormatter(ColoredFormatter())
    logging.basicConfig(level=logging.INFO, handlers=[console_handler])

    main()
