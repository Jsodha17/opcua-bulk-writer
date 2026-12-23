package com.opcua;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.milo.opcua.sdk.client.AddressSpace;
import org.eclipse.milo.opcua.sdk.client.OpcUaClient;
import org.eclipse.milo.opcua.sdk.client.nodes.UaNode;
import org.eclipse.milo.opcua.sdk.client.nodes.UaVariableNode;
import org.eclipse.milo.opcua.stack.core.Identifiers;
import org.eclipse.milo.opcua.stack.core.types.builtin.DataValue;
import org.eclipse.milo.opcua.stack.core.types.builtin.NodeId;
import org.eclipse.milo.opcua.stack.core.types.builtin.StatusCode;
import org.eclipse.milo.opcua.stack.core.types.builtin.Variant;
import org.eclipse.milo.opcua.stack.core.types.builtin.unsigned.Unsigned;
import org.eclipse.milo.opcua.stack.core.types.enumerated.NodeClass;

public class BulkOpcUaWriter {

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Usage: java -jar app.jar <endpoint> <parentNodeId> <value>");
            return;
        }

        String endpoint = args[0];
        String nodeIdText = args[1];
        String rawValue = args[2];

        OpcUaClient client = OpcUaClient.create(endpoint);

        try {
            client.connect().get();

            NodeId parentNodeId = NodeId.parse(nodeIdText);
            AddressSpace addressSpace = client.getAddressSpace();

            List<UaVariableNode> variables = new ArrayList<>();
            collectVariables(addressSpace, parentNodeId, variables, new HashSet<>());

            if (variables.isEmpty()) {
                System.out.println("No child Variable nodes found under " + parentNodeId);
                return;
            }

            System.out.println("Found " + variables.size() + " variable(s) under " + parentNodeId);

            List<NodeId> nodeIds = variables.stream()
                    .map(UaNode::getNodeId)
                    .collect(Collectors.toList());

            List<DataValue> dataValues = new ArrayList<>();
            for (UaVariableNode varNode : variables) {
                Object typedValue = convertValue(rawValue, varNode.getDataType());
                dataValues.add(new DataValue(new Variant(typedValue), null, null));
            }

            List<StatusCode> results = client.writeValues(nodeIds, dataValues).get();
                int updatedCount = 0;
            for (int i = 0; i < variables.size(); i++) {
                UaVariableNode varNode = variables.get(i);
                StatusCode status = results.get(i);
                if (status.isGood()) {
                        updatedCount++;
                    System.out.println("Updated " + varNode.getBrowseName().getName()
                            + " (" + varNode.getNodeId() + ") = " + rawValue);
                } else {
                    System.err.println("Failed " + varNode.getBrowseName().getName()
                            + " (" + varNode.getNodeId() + "): " + status);
                }
            }
            System.out.println("Summary: " + updatedCount + "/" + variables.size()
        + " node(s) updated with value " + rawValue);
        } finally {
            client.disconnect().get();
        }
    }

    private static void collectVariables(
            AddressSpace addressSpace,
            NodeId parentNodeId,
            List<UaVariableNode> variables,
            Set<NodeId> visited) throws Exception {

        if (!visited.add(parentNodeId)) {
            return;
        }

        List<? extends UaNode> children = addressSpace.browseNodes(parentNodeId);
        for (UaNode child : children) {
            if (child.getNodeClass() == NodeClass.Variable && child instanceof UaVariableNode varNode) {
                variables.add(varNode);
            } else if (child.getNodeClass() == NodeClass.Object) {
                collectVariables(addressSpace, child.getNodeId(), variables, visited);
            }
        }
    }

    private static Object convertValue(String rawValue, NodeId dataType) {
        if (Identifiers.Double.equals(dataType)) {
            return Double.parseDouble(rawValue);
        } else if (Identifiers.Float.equals(dataType)) {
            return Float.parseFloat(rawValue);
        } else if (Identifiers.Int32.equals(dataType)) {
            return Integer.parseInt(rawValue);
        } else if (Identifiers.Int64.equals(dataType)) {
            return Long.parseLong(rawValue);
        } else if (Identifiers.Int16.equals(dataType)) {
            return Short.parseShort(rawValue);
        } else if (Identifiers.UInt32.equals(dataType)) {
            return Unsigned.uint(rawValue);
        } else if (Identifiers.UInt64.equals(dataType)) {
            return Unsigned.ulong(rawValue);
        } else if (Identifiers.UInt16.equals(dataType)) {
            return Unsigned.ushort(rawValue);
        } else if (Identifiers.Boolean.equals(dataType)) {
            return Boolean.parseBoolean(rawValue);
        } else if (Identifiers.String.equals(dataType)) {
            return rawValue;
        }
        return Double.parseDouble(rawValue);
    }
}