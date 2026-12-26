.PHONY: build test vet clean

build:
	GOWORK=off go build -buildvcs=false -o bin/davis-agent ./cmd/davis-agent
	GOWORK=off go build -buildvcs=false -o bin/davis-cli ./cmd/davis-cli

test:
	GOWORK=off go test -v -race ./...

vet:
	GOWORK=off go vet ./...

clean:
	rm -rf bin/
