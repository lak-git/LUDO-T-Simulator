.PHONY: compile run jar clean test

compile:
	@python3 build.py compile

run:
	@python3 build.py run

jar:
	@python3 build.py jar

clean:
	@python3 build.py clean

test:
	@python3 build.py test
