import os, sys

if __name__ == "__main__": # if running as a script for individual testing
    sys.path.append(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))

from sources.tools.tools import Tools

class ScreenplayFormatter(Tools):
    """
    This class is a tool to allow the agent to save a screenplay draft to a file.
    A screenplay is not executable code, so this tool does not run anything,
    it only lets the LLM save the block content (via the ":filename" save
    mechanism shared by every Tools subclass) to the work directory.
    """
    def __init__(self):
        super().__init__()
        self.tag = "screenplay"
        self.name = "Screenplay Formatter"
        self.description = "This tool allows the agent to save a screenplay draft to a file."

    def execute(self, blocks: [str], safety=False) -> str:
        """
        There is nothing to execute for a screenplay, the content is only saved to disk.
        """
        return "Screenplay draft saved."

    def interpreter_feedback(self, output: str) -> str:
        """
        Provide feedback about the screenplay save.
        """
        if self.execution_failure_check(output):
            return f"[failure] Error while saving screenplay:\n{output}"
        return "[success] " + output

    def execution_failure_check(self, output: str) -> bool:
        """
        Saving a screenplay draft cannot fail at execution time.
        """
        return False

if __name__ == "__main__":
    tool = ScreenplayFormatter()
    print(tool.execute(["INT. KITCHEN - DAY\n\nA toaster hums."]))
