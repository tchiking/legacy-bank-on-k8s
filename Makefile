cluster:
	kind create cluster --config platform/kind-config.yaml

clean:
	kind delete cluster --name bank
